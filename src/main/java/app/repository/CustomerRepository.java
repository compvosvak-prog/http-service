package app.repository;

import app.domain.Customer;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

import java.util.List;

public interface CustomerRepository extends Repository<Customer, Long> {
    Customer save(Customer entity);

    Customer findById(long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Customer c where c.id = ?1")
    Customer lockById(long id);

    void deleteById(long id);

    @Query("select c from Customer c order by c.id")
    List<Customer> findAll();

    @Query("select distinct v.renter.id from Vehicle v where v.renter is not null")
    java.util.Set<Long> renterIds();
}
