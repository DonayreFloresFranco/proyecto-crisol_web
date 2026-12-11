package pe.edu.utp.crisol.acceso.security;

import org.junit.jupiter.api.Test;
import pe.edu.utp.crisol.acceso.domain.RoleName;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class RoleUseCasesTest {

    @Test
    void exposesExactlyTheFourOfficialRolesAndTheirDocumentedCases() {
        assertThat(RoleName.values()).containsExactly(
                RoleName.ADMINISTRADOR, RoleName.ASESOR, RoleName.RESPONSABLE_PEDIDOS, RoleName.CLIENTE);
        assertThat(Map.of(
                RoleName.ADMINISTRADOR, RoleUseCases.forRole(RoleName.ADMINISTRADOR),
                RoleName.ASESOR, RoleUseCases.forRole(RoleName.ASESOR),
                RoleName.RESPONSABLE_PEDIDOS, RoleUseCases.forRole(RoleName.RESPONSABLE_PEDIDOS),
                RoleName.CLIENTE, RoleUseCases.forRole(RoleName.CLIENTE)))
                .containsEntry(RoleName.ADMINISTRADOR, java.util.List.of("CU01", "CU02"))
                .containsEntry(RoleName.ASESOR, java.util.List.of("CU01", "CU03", "CU06", "CU07", "CU09", "CU13"))
                .containsEntry(RoleName.RESPONSABLE_PEDIDOS, java.util.List.of("CU01", "CU10", "CU11", "CU13"))
                .containsEntry(RoleName.CLIENTE, java.util.List.of("CU01", "CU04", "CU05", "CU08"));
    }
}
