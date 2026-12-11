package pe.edu.utp.crisol.acceso.repository;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import pe.edu.utp.crisol.acceso.domain.RoleName;
import pe.edu.utp.crisol.acceso.domain.UserAccount;

import java.util.List;
import java.util.Optional;

public interface UserAccountRepository extends JpaRepository<UserAccount, Integer> {

    @EntityGraph(attributePaths = {"role", "client"})
    Optional<UserAccount> findByEmail(String email);

    @EntityGraph(attributePaths = {"role", "client"})
    Optional<UserAccount> findWithRoleAndClientById(Integer id);

    boolean existsByEmail(String email);

    boolean existsByEmailAndIdNot(String email, Integer id);

    @EntityGraph(attributePaths = {"role", "client"})
    List<UserAccount> findAllByOrderByFullNameAsc();

    @Query("select user.id, user.fullName from UserAccount user where user.id in :ids")
    List<Object[]> findNamesByIds(@Param("ids") List<Integer> ids);

    @Query("select (count(user) > 0) from UserAccount user where user.role.name = :role")
    boolean existsAnyWithRole(@Param("role") RoleName role);
}
