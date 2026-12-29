package org.jahia.modules.usercleanuptool.service;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.osgi.service.cm.Configuration;
import org.osgi.service.cm.ConfigurationAdmin;

public class LdapConfigurationsTest {

    private static final String FACTORY = "org.jahia.services.usermanager.ldap";

    @Rule
    public final TemporaryFolder folder = new TemporaryFolder();

    private final ConfigurationAdmin admin = mock(ConfigurationAdmin.class);
    /** The file of each configuration by PID, empty for one that was not made from a file. */
    private final Map<String, String> files = new LinkedHashMap<>();
    private final Map<String, Configuration> configurations = new LinkedHashMap<>();
    private Object factory = new Factory();

    /** The method of JahiaLDAPConfigFactory that the tool reads. */
    public static class Factory {
        public String getConfigPID(String providerKey) {
            return "ldap.corp".equals(providerKey) ? FACTORY + ".1" : null;
        }
    }

    @Before
    public void setUp() throws Exception {
        when(admin.listConfigurations(anyString())).thenAnswer(call -> {
            String filter = call.getArgument(0);
            if (("(service.factoryPid=" + FACTORY + ")").equals(filter)) {
                return configurations.isEmpty() ? null : configurations.values().toArray(new Configuration[0]);
            }
            return configurations.keySet().stream()
                    .filter(pid -> ("(&(service.pid=" + pid + ")(felix.fileinstall.filename=*/" + files.get(pid) + "))").equals(filter))
                    .map(configurations::get).map(found -> new Configuration[] {found}).findFirst().orElse(null);
        });
    }

    private void configure(String number, String file) throws IOException {
        String pid = FACTORY + "." + number;
        Configuration configuration = mock(Configuration.class);
        when(configuration.getPid()).thenReturn(pid);
        configurations.put(pid, configuration);
        files.put(pid, file);
        if (!file.isEmpty()) {
            folder.newFile(file);
        }
    }

    private java.util.List<String> withoutProvider(String... keys) {
        Set<String> running = new HashSet<>(Arrays.asList(keys));
        return new LdapConfigurations(() -> admin, () -> factory, folder.getRoot()).withoutProvider(running);
    }

    @Test
    public void acceptsAServerWithoutLdapConfiguration() {
        assertEquals(Collections.emptyList(), withoutProvider());
        factory = null;
        assertEquals(Collections.emptyList(), withoutProvider());
    }

    @Test
    public void acceptsAConfigurationWhoseProviderIsRegistered() throws Exception {
        configure("1", FACTORY + "-corp.cfg");

        assertEquals(Collections.emptyList(), withoutProvider("ldap.corp"));
    }

    @Test
    public void namesTheFileOfAConfigurationWhoseModuleIsStopped() throws Exception {
        configure("1", FACTORY + "-corp.cfg");
        factory = null;

        assertEquals(Collections.singletonList(FACTORY + "-corp.cfg"), withoutProvider());
    }

    @Test
    public void namesOnlyTheConfigurationThatHasNoProvider() throws Exception {
        configure("1", FACTORY + "-corp.cfg");
        configure("2", FACTORY + "-other.cfg");

        assertEquals(Collections.singletonList(FACTORY + "-other.cfg"), withoutProvider("ldap.corp"));
        assertEquals(Arrays.asList(FACTORY + "-corp.cfg", FACTORY + "-other.cfg"), withoutProvider());
    }

    @Test
    public void namesThePidOfAConfigurationWithoutFile() throws Exception {
        configure("2", "");

        assertEquals(Collections.singletonList(FACTORY + ".2"), withoutProvider("ldap.corp"));
    }

    /** The values hold the password of the directory. */
    @Test
    public void neverReadsTheValuesOfAConfiguration() throws Exception {
        configure("1", FACTORY + "-corp.cfg");
        configure("2", FACTORY + "-other.cfg");
        withoutProvider("ldap.corp");

        for (Configuration configuration : configurations.values()) {
            verify(configuration, never()).getProperties();
            verify(configuration, never()).getProcessedProperties(org.mockito.ArgumentMatchers.any());
        }
    }

    @Test
    public void failsWhenTheConfigurationsCannotBeRead() throws Exception {
        final LdapConfigurations withoutAdmin = new LdapConfigurations(() -> null, () -> null, null);
        final Set<String> noKeys = Collections.emptySet();
        assertThrows(IllegalStateException.class, () -> withoutAdmin.withoutProvider(noKeys));
        configure("1", FACTORY + "-corp.cfg");
        factory = new Object();
        assertThrows(IllegalStateException.class, () -> withoutProvider("ldap.corp"));
        when(admin.listConfigurations(anyString())).thenThrow(new IOException("unreadable"));
        assertThrows(IllegalStateException.class, this::withoutProvider);
    }
}
