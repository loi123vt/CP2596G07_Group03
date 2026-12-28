package mypack.sbeans;

import jakarta.ejb.Local;
import java.util.List;
import mypack.ebeans.User;

@Local
public interface UserFacadeLocal {
    void create(User user);
    void edit(User user);
    void remove(User user);
    User find(Object id);
    List<User> findAll();
    int count();
    long countByRole(String role);
    User findByUsername(String username);
    User findByEmail(String email);
    List<User> findByRole(String role);
    List<User> searchUsers(String keyword, String role, Boolean active);
    boolean canDeleteUser(Integer userId);
}
