package pe.edu.utp.crisol.acceso.service;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.edu.utp.crisol.acceso.domain.CorporateClient;
import pe.edu.utp.crisol.acceso.repository.CorporateClientRepository;
import pe.edu.utp.crisol.acceso.web.dto.CorporateClientRequest;
import pe.edu.utp.crisol.acceso.web.dto.CorporateClientResponse;

import java.util.List;

@Service
public class CorporateClientService {

    private final CorporateClientRepository clients;

    public CorporateClientService(CorporateClientRepository clients) {
        this.clients = clients;
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    public List<CorporateClientResponse> list() {
        return clients.findAllByOrderByBusinessNameAsc().stream().map(CorporateClientResponse::from).toList();
    }

    @Transactional
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    public CorporateClientResponse create(CorporateClientRequest request) {
        String ruc = request.ruc().trim();
        if (clients.existsByTaxId(ruc)) {
            throw new DuplicateResourceException("Ya existe una empresa con ese RUC.");
        }

        CorporateClient client = new CorporateClient(
                ruc, request.razonSocial(), request.sector(), request.correoContacto(),
                request.telefono(), request.direccion());
        return CorporateClientResponse.from(save(client));
    }

    @Transactional
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    public CorporateClientResponse update(Integer id, CorporateClientRequest request) {
        CorporateClient client = clients.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("No se encontró la empresa solicitada."));
        String ruc = request.ruc().trim();
        if (clients.existsByTaxIdAndIdNot(ruc, id)) {
            throw new DuplicateResourceException("Ya existe una empresa con ese RUC.");
        }

        client.updateDetails(ruc, request.razonSocial(), request.sector(), request.correoContacto(),
                request.telefono(), request.direccion());
        return CorporateClientResponse.from(save(client));
    }

    @Transactional
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    public CorporateClientResponse deactivate(Integer id) {
        CorporateClient client = clients.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("No se encontró la empresa solicitada."));
        client.deactivate();
        return CorporateClientResponse.from(save(client));
    }

    private CorporateClient save(CorporateClient client) {
        try {
            return clients.saveAndFlush(client);
        } catch (DataIntegrityViolationException exception) {
            throw new DuplicateResourceException("Ya existe una empresa con ese RUC o correo de contacto.");
        }
    }
}
