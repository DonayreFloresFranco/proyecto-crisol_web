package pe.edu.utp.crisol.acceso.web;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import pe.edu.utp.crisol.acceso.service.UserAccountService;
import pe.edu.utp.crisol.acceso.web.dto.CreateUserRequest;
import pe.edu.utp.crisol.acceso.web.dto.CreatedUserResponse;
import pe.edu.utp.crisol.acceso.web.dto.UserResponse;
import pe.edu.utp.crisol.acceso.web.dto.UpdateUserRequest;

import java.util.List;

@RestController
@RequestMapping("/api/v1/admin/users")
@PreAuthorize("hasRole('ADMINISTRADOR')")
public class UserManagementController {

    private final UserAccountService service;

    public UserManagementController(UserAccountService service) {
        this.service = service;
    }

    @GetMapping
    public List<UserResponse> list() {
        return service.list();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CreatedUserResponse create(@Valid @RequestBody CreateUserRequest request) {
        return service.create(request);
    }

    @PostMapping("/{id}/deactivate")
    public UserResponse deactivate(@PathVariable Integer id) {
        return service.deactivate(id);
    }

    @PutMapping("/{id}")
    public UserResponse update(@PathVariable Integer id, @Valid @RequestBody UpdateUserRequest request) {
        return service.update(id, request);
    }
}
