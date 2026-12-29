package org.jahia.modules.usercleanuptool.service;

import java.lang.reflect.InvocationTargetException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Supplier;

import org.jahia.services.content.JCRStoreProvider;

/**
 * The providers that are registered in the module external-provider-users-groups, mounted or not. A provider that Jahia
 * unmounts after some errors is still in this list.
 *
 * <p>That module is optional, and it can start after this one. An optional import would then stay unresolved, and the
 * providers would be ignored without a sign. So the service is looked up by name for each reading, and read by reflection.
 */
class RegisteredProviders implements Supplier<List<JCRStoreProvider>> {

    static final String SERVICE_NAME = "org.jahia.modules.external.users.ExternalUserGroupService";

    private final Supplier<Object> service;

    /** @param service gives the ExternalUserGroupService, or null when it is not installed */
    RegisteredProviders(Supplier<Object> service) {
        this.service = service;
    }

    /** @throws IllegalStateException if the service exists but cannot be read */
    @Override
    public List<JCRStoreProvider> get() {
        final Object registry = service.get();
        if (registry == null) {
            return Collections.emptyList();
        }
        final List<JCRStoreProvider> providers = new ArrayList<>();
        for (Object registration : ((Map<?, ?>) read(registry, "getRegisteredProviders")).values()) {
            providers.add((JCRStoreProvider) read(registration, "getUserProvider"));
            providers.add((JCRStoreProvider) read(registration, "getGroupProvider"));
        }
        providers.removeIf(Objects::isNull); // a directory without groups
        return providers;
    }

    private static Object read(Object target, String getter) {
        try {
            return target.getClass().getMethod(getter).invoke(target);
        } catch (NoSuchMethodException | IllegalAccessException | InvocationTargetException e) {
            throw new IllegalStateException("Cannot read the registered user and group providers", e);
        }
    }
}
