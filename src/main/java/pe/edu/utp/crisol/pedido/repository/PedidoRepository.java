package pe.edu.utp.crisol.pedido.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import pe.edu.utp.crisol.pedido.domain.Pedido;

import java.util.List;
import java.util.Optional;
import java.time.LocalDateTime;
import pe.edu.utp.crisol.pedido.domain.PedidoStatus;

public interface PedidoRepository extends JpaRepository<Pedido, Integer> {

    boolean existsByQuoteId(Integer quoteId);

    boolean existsByCode(String code);

    @EntityGraph(attributePaths = {"quote", "quote.request", "quote.request.client", "responsible"})
    List<Pedido> findAllByOrderByGenerationDateDesc();

    @EntityGraph(attributePaths = {"quote", "quote.request", "quote.request.client", "responsible"})
    List<Pedido> findByQuoteRequestClientIdOrderByGenerationDateDesc(Integer clientId);

    @EntityGraph(attributePaths = {
            "quote", "quote.request", "quote.request.client", "quote.details", "quote.details.product",
            "quote.response", "responsible"})
    Optional<Pedido> findWithDetailsById(Integer id);

    @EntityGraph(attributePaths = {
            "quote", "quote.request", "quote.request.client", "quote.details", "quote.details.product",
            "quote.response", "responsible"})
    List<Pedido> findWithDetailsByQuoteRequestId(Integer requestId);

    boolean existsByIdAndQuoteRequestClientId(Integer id, Integer clientId);

    @Query("select order.status, count(order), coalesce(sum(order.quote.total), 0) from Pedido order "
            + "where order.generationDate >= :from and order.generationDate < :until "
            + "and (:status is null or order.status = :status) group by order.status")
    List<Object[]> aggregateByStatusAndGenerationPeriod(@Param("from") LocalDateTime from,
                                                        @Param("until") LocalDateTime until,
                                                        @Param("status") PedidoStatus status);

    @Query("select count(order), coalesce(sum(order.quote.total), 0) from Pedido order "
            + "where order.generationDate >= :from and order.generationDate < :until "
            + "and (:status is null or order.status = :status)")
    Object[] aggregateGenerationPeriod(@Param("from") LocalDateTime from,
                                       @Param("until") LocalDateTime until,
                                       @Param("status") PedidoStatus status);

    @Query("select function('date', order.generationDate), count(order), coalesce(sum(order.quote.total), 0) "
            + "from Pedido order where order.generationDate >= :from and order.generationDate < :until "
            + "and (:status is null or order.status = :status) "
            + "group by function('date', order.generationDate) order by function('date', order.generationDate)")
    List<Object[]> aggregateGenerationDate(@Param("from") LocalDateTime from,
                                           @Param("until") LocalDateTime until,
                                           @Param("status") PedidoStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select pedido from Pedido pedido join fetch pedido.quote quote "
            + "join fetch quote.request where pedido.id = :id")
    Optional<Pedido> findByIdForUpdate(@Param("id") Integer id);
}
