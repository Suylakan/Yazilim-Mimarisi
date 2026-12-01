package tr.edu.klu.yurt.ui.factory;

import tr.edu.klu.yurt.model.Role;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;

/** Role karşılık gelen {@link RoleViewFactory} örneğini verir. */
public final class RoleViewFactories {

    private static final Map<Role, RoleViewFactory> FACTORIES;

    static {
        Map<Role, RoleViewFactory> factories = new EnumMap<>(Role.class);
        factories.put(Role.STUDENT, new StudentViewFactory());
        factories.put(Role.STAFF, new StaffViewFactory());
        FACTORIES = Collections.unmodifiableMap(factories);
    }

    private RoleViewFactories() {
    }

    public static RoleViewFactory forRole(Role role) {
        RoleViewFactory factory = FACTORIES.get(role);
        if (factory == null) {
            throw new IllegalArgumentException("Bu rol için ekran tanımlı değil: " + role);
        }
        return factory;
    }
}
