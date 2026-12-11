package pe.edu.utp.crisol.acceso.security;

import pe.edu.utp.crisol.acceso.domain.RoleName;

import java.util.List;
import java.util.Map;

public final class RoleUseCases {

    private static final Map<RoleName, List<String>> USE_CASES = Map.of(
            RoleName.ADMINISTRADOR, List.of("CU01", "CU02"),
            RoleName.ASESOR, List.of("CU01", "CU03", "CU06", "CU07", "CU09", "CU13"),
            RoleName.RESPONSABLE_PEDIDOS, List.of("CU01", "CU10", "CU11", "CU13"),
            RoleName.CLIENTE, List.of("CU01", "CU04", "CU05", "CU08"));

    private RoleUseCases() {
    }

    public static List<String> forRole(RoleName role) {
        return USE_CASES.get(role);
    }
}
