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

    @Query(value = """
            select c.* from customers c
            where cast(?1 as boolean) is null
               or exists (select 1 from vehicles v where v.renter_id = c.id) = ?1
            order by c.id
            """, nativeQuery = true)
    List<Customer> findByRenting(Boolean renting);
}
