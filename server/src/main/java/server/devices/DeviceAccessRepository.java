package server.devices;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface DeviceAccessRepository extends JpaRepository<DeviceAccess, UUID> {

    @Query("SELECT da FROM DeviceAccess da JOIN FETCH da.device WHERE da.user.id = :userId")
    List<DeviceAccess> findAllByUserIdWithDevice(@Param("userId") UUID userId);

    @Query("SELECT da.role FROM DeviceAccess da WHERE da.device.id = :deviceId AND da.user.id = :userId")
    Optional<AccessRole> findRole(@Param("deviceId") UUID deviceId, @Param("userId") UUID userId);

    @Query("SELECT COUNT(da) > 0 FROM DeviceAccess da WHERE da.device.id = :deviceId AND da.user.id = :userId")
    boolean existsByDeviceIdAndUserId(@Param("deviceId") UUID deviceId, @Param("userId") UUID userId);

    @Query("SELECT COUNT(da) > 0 FROM DeviceAccess da "
            + "WHERE da.device.id = :deviceId AND da.user.id = :userId AND da.role = :role")
    boolean existsByDeviceIdAndUserIdAndRole(@Param("deviceId") UUID deviceId, @Param("userId") UUID userId,
                                             @Param("role") AccessRole role);
}