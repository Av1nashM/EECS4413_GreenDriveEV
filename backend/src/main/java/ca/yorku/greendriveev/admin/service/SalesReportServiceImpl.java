package ca.yorku.greendriveev.admin.service;

import ca.yorku.greendriveev.admin.dto.SalesReportDTO;
import ca.yorku.greendriveev.admin.dto.VehicleSalesDTO;
import ca.yorku.greendriveev.admin.exception.InvalidReportRequestException;
import ca.yorku.greendriveev.admin.repository.SalesReportRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;

/** PB26: months are in server time, the same clock that stamps orders. */
@Service
public class SalesReportServiceImpl implements SalesReportService {

    private final SalesReportRepository sales;

    public SalesReportServiceImpl(SalesReportRepository sales) {
        this.sales = sales;
    }

    @Override
    @Transactional(readOnly = true)
    public SalesReportDTO monthlyReport(Integer year, Integer month) {
        YearMonth period = period(year, month);
        LocalDateTime from = period.atDay(1).atStartOfDay();
        LocalDateTime to = period.plusMonths(1).atDay(1).atStartOfDay();

        List<VehicleSalesDTO> vehicles = sales.salesByVehicle(from, to).stream()
                .map(v -> new VehicleSalesDTO(v.getVehicleId(), v.getName(), v.getQuantity(),
                        BigDecimal.valueOf(v.getRevenue()).setScale(2, RoundingMode.HALF_UP)))
                .toList();

        return new SalesReportDTO(
                period.getYear(),
                period.getMonthValue(),
                sales.countOrders(from, to),
                vehicles.stream().mapToLong(VehicleSalesDTO::quantity).sum(),
                vehicles.stream().map(VehicleSalesDTO::revenue)
                        .reduce(new BigDecimal("0.00"), BigDecimal::add),
                vehicles);
    }

    private static YearMonth period(Integer year, Integer month) {
        if (year == null && month == null) {
            return YearMonth.now();
        }
        if (year == null || month == null || year < 2000 || year > 2100 || month < 1 || month > 12) {
            throw new InvalidReportRequestException(
                    "Provide both year (2000-2100) and month (1-12), or neither.");
        }
        return YearMonth.of(year, month);
    }
}
