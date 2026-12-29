package org.jahia.modules.usercleanuptool.service;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.mockito.Mockito.mock;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import org.jahia.services.content.JCRStoreProvider;
import org.junit.Test;

public class RegisteredProvidersTest {

    private static final JCRStoreProvider USERS = mock(JCRStoreProvider.class);
    private static final JCRStoreProvider GROUPS = mock(JCRStoreProvider.class);

    /** The methods of ExternalUserGroupService that the tool reads. */
    public static class Service {
        public Map<String, Object> getRegisteredProviders() {
            Map<String, Object> registrations = new LinkedHashMap<>();
            registrations.put("ldap", new Registration(USERS, GROUPS));
            registrations.put("no-groups", new Registration(USERS, null));
            return registrations;
        }
    }

    /** The methods of UserGroupProviderRegistration that the tool reads. */
    public static class Registration {
        private final JCRStoreProvider users;
        private final JCRStoreProvider groups;

        Registration(JCRStoreProvider users, JCRStoreProvider groups) {
            this.users = users;
            this.groups = groups;
        }

        public JCRStoreProvider getUserProvider() {
            return users;
        }

        public JCRStoreProvider getGroupProvider() {
            return groups;
        }
    }

    @Test
    public void readsTheUserAndGroupProvidersOfEachRegistration() {
        assertEquals(Arrays.asList(USERS, GROUPS, USERS), new RegisteredProviders(Service::new).get());
    }

    @Test
    public void readsNothingWhenTheServiceIsNotInstalled() {
        assertEquals(Collections.emptyList(), new RegisteredProviders(() -> null).get());
    }

    @Test
    public void failsWhenTheServiceCannotBeRead() {
        final RegisteredProviders unreadable = new RegisteredProviders(Object::new);

        assertThrows(IllegalStateException.class, unreadable::get);
    }
}
