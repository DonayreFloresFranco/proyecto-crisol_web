package pe.edu.utp.crisol.acceso.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import pe.edu.utp.crisol.acceso.domain.CorporateClient;

import java.util.List;

public interface CorporateClientRepository extends JpaRepository<CorporateClient, Integer> {

    boolean existsByTaxId(String taxId);

    boolean existsByTaxIdAndIdNot(String taxId, Integer id);

    List<CorporateClient> findAllByOrderByBusinessNameAsc();
}
