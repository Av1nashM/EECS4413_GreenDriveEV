package ca.yorku.greendriveev.analytics.service;

import ca.yorku.greendriveev.model.Vehicle;
import ca.yorku.greendriveev.repository.VehicleRepository;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.Map;
import java.util.stream.Collectors;

/** Display names for the vehicle ids stored on events. */
@Component
public class VehicleNames {

    private final VehicleRepository vehicles;

    public VehicleNames(VehicleRepository vehicles) {
        this.vehicles = vehicles;
    }

    public Map<Long, String> forIds(Collection<Long> ids) {
        return vehicles.findAllById(ids).stream()
                .collect(Collectors.toMap(Vehicle::getId, VehicleNames::name));
    }

    public static String name(Vehicle v) {
        return v.getYear() + " " + v.getMake() + " " + v.getModel();
    }
}
