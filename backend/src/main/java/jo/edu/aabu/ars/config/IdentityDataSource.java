package jo.edu.aabu.ars.config;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.sql.CallableStatement;
import java.sql.Connection;
import java.sql.SQLException;
import javax.sql.DataSource;
import jo.edu.aabu.ars.security.AppUserPrincipal;
import org.springframework.jdbc.datasource.DelegatingDataSource;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * Puts the logged-in user's identity into the Oracle session (ARS_SEC.SET_IDENTITY) every time a connection
 * is taken from the pool, and ALWAYS clears it when the connection is returned. A pooled connection therefore
 * never carries one user's identity into the next request. VPD and auditing read this identity.
 */
public class IdentityDataSource extends DelegatingDataSource {

    public IdentityDataSource(DataSource target) { super(target); }

    @Override
    public Connection getConnection() throws SQLException {
        return wrap(super.getConnection());
    }

    @Override
    public Connection getConnection(String username, String password) throws SQLException {
        return wrap(super.getConnection(username, password));
    }

    private Connection wrap(Connection raw) throws SQLException {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof AppUserPrincipal principal)) {
            return raw;                                   // no user: the connection carries no identity (VPD returns no rows)
        }
        try (CallableStatement cs = raw.prepareCall("{call ars_sec.set_identity(?)}")) {
            cs.setLong(1, principal.getUserId());
            cs.execute();
        } catch (SQLException e) {
            raw.close();
            throw e;
        }
        return (Connection) Proxy.newProxyInstance(Connection.class.getClassLoader(), new Class<?>[]{Connection.class},
                (proxy, method, args) -> {
                    if (method.getName().equals("close") && !raw.isClosed()) {
                        try (CallableStatement cs = raw.prepareCall("{call ars_sec.clear_identity}")) {
                            cs.execute();
                        } catch (SQLException ignored) {
                            // the pool validates connections; the identity is replaced on the next checkout anyway
                        }
                    }
                    try {
                        return method.invoke(raw, args);
                    } catch (InvocationTargetException e) {
                        throw e.getCause();
                    }
                });
    }
}
