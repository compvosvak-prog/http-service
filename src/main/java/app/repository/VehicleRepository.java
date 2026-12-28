package app.repository;

import app.domain.Vehicle;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

import java.util.List;

public interface VehicleRepository extends Repository<Vehicle, Long> {
    Vehicle save(Vehicle entity);

    Vehicle findById(long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select v from Vehicle v where v.id = ?1")
    Vehicle lockById(long id);

    void deleteById(long id);

    @Query("select v from Vehicle v left join fetch v.renter order by v.id")
    List<Vehicle> findAll();

    List<Vehicle> findByRenterIdOrderById(long renterId);
}
