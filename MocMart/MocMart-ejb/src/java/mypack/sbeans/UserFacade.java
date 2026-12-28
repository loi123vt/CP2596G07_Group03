package mypack.sbeans;

import jakarta.ejb.Stateless;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.TypedQuery;
import java.util.List;
import mypack.ebeans.User;

@Stateless
public class UserFacade extends AbstractFacade<User> implements UserFacadeLocal {
    @PersistenceContext(unitName = "MocMart-ejbPU")
    private EntityManager em;

    @Override
    protected EntityManager getEntityManager() { return em; }

    public UserFacade() { super(User.class); }

    @Override
    public User findByUsername(String username) {
        if (username == null) return null;
        List<User> list = em.createQuery("SELECT u FROM User u WHERE LOWER(u.username) = :u", User.class)
                .setParameter("u", username.trim().toLowerCase())
                .getResultList();
        return list.isEmpty() ? null : list.get(0);
    }

    @Override
    public User findByEmail(String email) {
        if (email == null) return null;
        List<User> list = em.createQuery("SELECT u FROM User u WHERE LOWER(u.email) = :e", User.class)
                .setParameter("e", email.trim().toLowerCase())
                .getResultList();
        return list.isEmpty() ? null : list.get(0);
    }

    @Override
    public long countByRole(String role) {
        return em.createQuery("SELECT COUNT(u) FROM User u WHERE u.role = :r", Long.class)
                .setParameter("r", role).getSingleResult();
    }

    @Override
    public List<User> findByRole(String role) {
        return em.createQuery("SELECT u FROM User u WHERE u.role = :r ORDER BY u.userId ASC", User.class)
                .setParameter("r", role)
                .getResultList();
    }

    @Override
    public List<User> searchUsers(String keyword, String role, Boolean active) {
        StringBuilder jpql = new StringBuilder("SELECT u FROM User u WHERE 1=1");
        if (keyword != null && !keyword.isBlank()) {
            jpql.append(" AND (LOWER(u.username) LIKE :kw OR LOWER(u.email) LIKE :kw OR LOWER(u.fullName) LIKE :kw OR LOWER(u.firstName) LIKE :kw OR LOWER(u.lastName) LIKE :kw OR u.mobile LIKE :kw)");
        }
        if (role != null && !role.isBlank()) {
            jpql.append(" AND u.role = :role");
        }
        if (active != null) {
            jpql.append(" AND u.active = :active");
        }
        jpql.append(" ORDER BY u.userId ASC");
        TypedQuery<User> q = em.createQuery(jpql.toString(), User.class);
        if (keyword != null && !keyword.isBlank()) {
            q.setParameter("kw", "%" + keyword.trim().toLowerCase() + "%");
        }
        if (role != null && !role.isBlank()) {
            q.setParameter("role", role);
        }
        if (active != null) {
            q.setParameter("active", active);
        }
        return q.getResultList();
    }

    @Override
    public boolean canDeleteUser(Integer userId) {
        long orders = em.createQuery("SELECT COUNT(o) FROM Order o WHERE o.user.userId = :id", Long.class)
                .setParameter("id", userId).getSingleResult();
        long reviews = em.createQuery("SELECT COUNT(r) FROM Review r WHERE r.user.userId = :id", Long.class)
                .setParameter("id", userId).getSingleResult();
        long shifts = em.createQuery("SELECT COUNT(s) FROM ShiftRegistration s WHERE s.user.userId = :id", Long.class)
                .setParameter("id", userId).getSingleResult();
        long actions = em.createQuery("SELECT COUNT(a) FROM StaffActionLog a WHERE a.user.userId = :id", Long.class)
                .setParameter("id", userId).getSingleResult();
        long salaries = em.createQuery("SELECT COUNT(sal) FROM Salary sal WHERE sal.user.userId = :id", Long.class)
                .setParameter("id", userId).getSingleResult();
        return (orders + reviews + shifts + actions + salaries) == 0;
    }
}
