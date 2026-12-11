package pe.edu.utp.crisol.acceso.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import pe.edu.utp.crisol.acceso.domain.AccountStatus;
import pe.edu.utp.crisol.acceso.domain.CorporateClient;
import pe.edu.utp.crisol.acceso.repository.CorporateClientRepository;
import pe.edu.utp.crisol.acceso.web.dto.CorporateClientRequest;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CorporateClientServiceTest {

    private final CorporateClientRepository repository = mock(CorporateClientRepository.class);
    private final CorporateClientService service = new CorporateClientService(repository);

    @BeforeEach
    void resetRepository() {
        reset(repository);
    }

    @Test
    void createsCompanyWithNormalizedContactEmail() {
        when(repository.existsByTaxId("20123456789")).thenReturn(false);
        when(repository.saveAndFlush(any(CorporateClient.class))).thenAnswer(invocation -> invocation.getArgument(0));

        var saved = service.create(request("20123456789", " CONTACTO@EMPRESA.PE "));

        assertThat(saved.correoContacto()).isEqualTo("contacto@empresa.pe");
        assertThat(saved.estado()).isEqualTo(AccountStatus.ACTIVO);
    }

    @Test
    void rejectsDuplicateRucBeforeWriting() {
        when(repository.existsByTaxId("20123456789")).thenReturn(true);

        assertThatThrownBy(() -> service.create(request("20123456789", "contacto@empresa.pe")))
                .isInstanceOf(DuplicateResourceException.class);
        verify(repository, never()).saveAndFlush(any(CorporateClient.class));
    }

    @Test
    void updatesAndDeactivatesWithoutDeletingTheCompany() {
        CorporateClient client = new CorporateClient("20123456789", "Original", "Educación",
                "contacto@empresa.pe", null, null);
        when(repository.findById(3)).thenReturn(Optional.of(client));
        when(repository.existsByTaxIdAndIdNot("20123456789", 3)).thenReturn(false);
        when(repository.saveAndFlush(client)).thenReturn(client);

        var updated = service.update(3, request("20123456789", " nuevo@empresa.pe "));
        var inactive = service.deactivate(3);

        assertThat(updated.correoContacto()).isEqualTo("nuevo@empresa.pe");
        assertThat(inactive.estado()).isEqualTo(AccountStatus.INACTIVO);
        verify(repository, times(2)).saveAndFlush(client);
    }

    private CorporateClientRequest request(String ruc, String contactEmail) {
        return new CorporateClientRequest(ruc, "Empresa Prueba", "Educación", contactEmail, null, null);
    }
}
