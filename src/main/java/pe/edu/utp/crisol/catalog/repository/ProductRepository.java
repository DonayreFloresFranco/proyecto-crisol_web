package pe.edu.utp.crisol.catalog.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import pe.edu.utp.crisol.catalog.domain.Product;

import java.util.List;

public interface ProductRepository extends JpaRepository<Product, Integer> {

    boolean existsByCode(String code);

    boolean existsByCodeAndIdNot(String code, Integer id);

    List<Product> findAllByOrderByTitleAsc();

    List<Product> findAllByAvailableTrueOrderByTitleAsc();

    List<Product> findByCodeContainingIgnoreCaseOrTitleContainingIgnoreCaseOrderByTitleAsc(
            String code, String title);

    @Query("select product from Product product where product.available = true "
            + "and (lower(product.code) like lower(concat('%', :query, '%')) "
            + "or lower(product.title) like lower(concat('%', :query, '%'))) order by product.title asc")
    List<Product> searchAvailableByCodeOrTitle(@Param("query") String query);

}
