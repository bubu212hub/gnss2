package com.example.gnss.service;

import com.example.gnss.dto.SppResult;
import org.hipparchus.geometry.euclidean.threed.Vector3D;
import org.hipparchus.linear.*;
import org.orekit.propagation.analytical.gnss.GNSSPropagatorBuilder;
import org.orekit.propagation.analytical.gnss.data.GPSLegacyNavigationMessage;
import org.orekit.files.rinex.navigation.RinexNavigation;
import org.orekit.files.rinex.observation.ObservationData;
import org.orekit.files.rinex.observation.ObservationDataSet;
import org.orekit.files.rinex.observation.RinexObservation;
import org.orekit.frames.FramesFactory;
import org.orekit.frames.Frame;
import org.orekit.time.AbsoluteDate;
import org.orekit.utils.Constants;
import org.orekit.utils.IERSConventions;
import org.orekit.utils.PVCoordinates;
import org.springframework.context.annotation.DependsOn;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

@Service
@DependsOn("dataProvidersManager") // 强制要求先加载 Orekit 数据配置
public class SppService {

    private static final double C = Constants.SPEED_OF_LIGHT;
    private static final double OMEGA_E = Constants.WGS84_EARTH_ANGULAR_VELOCITY;

    /**
     * SPP 主解算方法
     */
    public SppResult solveSPP(RinexObservation rinexObs, RinexNavigation nav) {
        List<SppResult.SppEpoch> results = new ArrayList<>();

        // 获取 GPS 导航电文映射 (SatID -> Messages)
        Map<String, List<GPSLegacyNavigationMessage>> gpsNavMap = nav.getGPSLegacyNavigationMessages();

        // 将观测数据按时间分组
        Map<AbsoluteDate, List<ObservationDataSet>> epochs = rinexObs.getObservationDataSets().stream()
                .collect(Collectors.groupingBy(ObservationDataSet::getDate, TreeMap::new, Collectors.toList()));

        // 接收机初始状态 [X, Y, Z, c*dt]
        double[] state = {0.0, 0.0, 0.0, 0.0};

        for (Map.Entry<AbsoluteDate, List<ObservationDataSet>> entry : epochs.entrySet()) {
            AbsoluteDate date = entry.getKey();
            List<ObservationDataSet> obsList = entry.getValue();

            try {
                // 迭代解算该历元
                state = solveEpoch(date, obsList, gpsNavMap, state);

                results.add(new SppResult.SppEpoch(
                        date.toString(), state[0], state[1], state[2], state[3]
                ));
            } catch (Exception e) {
                // 忽略卫星不足或不收敛的历元
                // System.err.println("历元解算跳过: " + e.getMessage());
            }
        }
        return new SppResult(results);
    }

    private double[] solveEpoch(AbsoluteDate date, List<ObservationDataSet> obsList,
                                Map<String, List<GPSLegacyNavigationMessage>> navMap, double[] lastPos) {

        // 在方法内部动态获取 ITRF 坐标系，避免类加载时的静态初始化冲突
        Frame ecefFrame = FramesFactory.getITRF(IERSConventions.IERS_2010, true);

        double[] x = Arrays.copyOf(lastPos, 4);
        // 如果没有初值，设为地球表面
        if (x[0] == 0 && x[1] == 0 && x[2] == 0) {
            x[0] = 6378137.0;
        }

        for (int iter = 0; iter < 10; iter++) {
            List<double[]> jacobian = new ArrayList<>();
            List<Double> residuals = new ArrayList<>();

            for (ObservationDataSet ds : obsList) {
                // 获取卫星 ID
                String satId = ds.getSatellite().getSystem().getKey() + String.format("%02d", ds.getSatellite().getPRN());
                if (!satId.startsWith("G")) continue;

                double pr = getPseudorange(ds);
                GPSLegacyNavigationMessage msg = findClosestMessage(navMap.get(satId), date);
                if (Double.isNaN(pr) || msg == null) continue;

                // 1. 计算发射时刻 (考虑信号传播延迟)
                double travelTime = pr / C;
                AbsoluteDate t_tx = date.shiftedBy(-travelTime);

                // 2. 获取卫星位置和钟差
                var propagator = new GNSSPropagatorBuilder(msg).build();
                PVCoordinates pv = propagator.getPVCoordinates(t_tx, ecefFrame);
                Vector3D satPos = pv.getPosition();

                // 计算包含相对论效应和 TGD 的卫星钟差
                double d_sat_clk = calculateSatClockError(msg, t_tx) * C;

                // 3. 几何距离与 Sagnac 效应(地球自转改正)
                double dx = x[0] - satPos.getX();
                double dy = x[1] - satPos.getY();
                double dz = x[2] - satPos.getZ();
                double rho = Math.sqrt(dx*dx + dy*dy + dz*dz);
                double sagnac = (OMEGA_E / C) * (satPos.getX() * x[1] - satPos.getY() * x[0]);

                // 4. 计算残差与构建 Jacobian 矩阵
                double expected = rho + x[3] - d_sat_clk + sagnac;
                residuals.add(pr - expected);
                jacobian.add(new double[]{ dx/rho, dy/rho, dz/rho, 1.0 });
            }

            if (jacobian.size() < 4) throw new RuntimeException("可见卫星不足4颗");

            RealMatrix A = MatrixUtils.createRealMatrix(jacobian.toArray(new double[0][]));
            RealVector b = MatrixUtils.createRealVector(residuals.stream().mapToDouble(d->d).toArray());

            // 使用 QR 分解求解最小二乘，比 LU 分解更稳定
            DecompositionSolver solver = new QRDecomposition(A).getSolver();
            RealVector delta = solver.solve(b);

            x[0] += delta.getEntry(0);
            x[1] += delta.getEntry(1);
            x[2] += delta.getEntry(2);
            x[3] += delta.getEntry(3);

            // 收敛判断
            if (delta.getNorm() < 0.001) break;
        }
        return x;
    }

    private GPSLegacyNavigationMessage findClosestMessage(List<GPSLegacyNavigationMessage> messages, AbsoluteDate date) {
        if (messages == null || messages.isEmpty()) return null;
        GPSLegacyNavigationMessage best = null;
        double minDt = Double.MAX_VALUE;
        for (GPSLegacyNavigationMessage msg : messages) {
            // 使用 getDate() 获取星历参考时间
            double dt = Math.abs(msg.getDate().durationFrom(date));
            if (dt < minDt) {
                minDt = dt;
                best = msg;
            }
        }
        return (minDt > 7200) ? null : best;
    }

    private double calculateSatClockError(GPSLegacyNavigationMessage msg, AbsoluteDate t_tx) {
        double dt = t_tx.durationFrom(msg.getDate());

        // 1. 基本多项式钟差
        double poly = msg.getAf0() + msg.getAf1() * dt + msg.getAf2() * dt * dt;

        // 2. 相对论效应改正 (F * e * sqrtA * sinM)
        double F = -4.442807633e-10;
        double rel = F * msg.getE() * msg.getSqrtA() * Math.sin(msg.getM0());

        // 3. 减去群时延 TGD
        return poly + rel - msg.getTGD();
    }

    private double getPseudorange(ObservationDataSet ds) {
        return ds.getObservationData().stream()
                .filter(d -> d.getObservationType().toString().contains("C1"))
                .findFirst()
                .map(ObservationData::getValue)
                .orElse(Double.NaN);
    }
}