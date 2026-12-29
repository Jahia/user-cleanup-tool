package org.jahia.modules.usercleanuptool.service;

import java.io.File;
import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

import org.osgi.framework.InvalidSyntaxException;
import org.osgi.service.cm.Configuration;
import org.osgi.service.cm.ConfigurationAdmin;

/**
 * The configurations of LDAP directories that have no provider, for example because the LDAP module is stopped. A
 * configuration stays when its module stops, so it proves that the users of its directory can still exist.
 *
 * <p>Only the identifiers of the configurations are read, never their values: they hold the password of the directory.
 */
class LdapConfigurations {

    static final String FACTORY_PID = "org.jahia.services.usermanager.ldap";
    /** The service of the LDAP module that knows the configuration of each provider. */
    static final String FACTORY_SERVICE = FACTORY_PID + ".JahiaLDAPConfigFactory";

    private final Supplier<ConfigurationAdmin> admin;
    private final Supplier<Object> factory;
    private final File folder;

    /**
     * @param factory gives the JahiaLDAPConfigFactory, or null while the LDAP module is not running
     * @param folder the folder of the configuration files, or null when it is not known
     */
    LdapConfigurations(Supplier<ConfigurationAdmin> admin, Supplier<Object> factory, File folder) {
        this.admin = admin;
        this.factory = factory;
        this.folder = folder;
    }

    /**
     * Returns the name of each configuration that none of the given providers uses: its file, or else its PID.
     *
     * @throws IllegalStateException if the configurations cannot be read
     */
    List<String> withoutProvider(Set<String> runningKeys) {
        final ConfigurationAdmin configurationAdmin = admin.get();
        if (configurationAdmin == null) {
            throw new IllegalStateException("Cannot read the LDAP configurations: there is no ConfigurationAdmin");
        }
        try {
            final Configuration[] configurations = configurationAdmin.listConfigurations("(service.factoryPid=" + FACTORY_PID + ")");
            final List<String> found = new ArrayList<>();
            if (configurations != null) {
                final Set<String> used = usedPids(runningKeys);
                for (Configuration configuration : configurations) {
                    if (!used.contains(configuration.getPid())) {
                        found.add(nameOf(configuration.getPid(), configurationAdmin));
                    }
                }
            }
            return found;
        } catch (IOException | InvalidSyntaxException | ReflectiveOperationException e) {
            throw new IllegalStateException("Cannot read the LDAP configurations", e);
        }
    }

    private Set<String> usedPids(Set<String> runningKeys) throws NoSuchMethodException, IllegalAccessException, InvocationTargetException {
        final Set<String> pids = new HashSet<>();
        final Object service = factory.get();
        if (service != null) {
            for (String key : runningKeys) {
                pids.add((String) service.getClass().getMethod("getConfigPID", String.class).invoke(service, key));
            }
        }
        return pids;
    }

    /** The PID does not tell the administrator which file it is. A filter finds the file without reading any value. */
    private String nameOf(String pid, ConfigurationAdmin configurationAdmin) throws IOException, InvalidSyntaxException {
        final String[] files = folder == null ? null : folder.list((parent, name) -> name.startsWith(FACTORY_PID + "-"));
        if (files != null) {
            for (String file : files) {
                if (configurationAdmin.listConfigurations("(&(service.pid=" + escape(pid) + ")(felix.fileinstall.filename=*/" + escape(file) + "))") != null) {
                    return file;
                }
            }
        }
        return pid;
    }

    private static String escape(String value) {
        return value.replaceAll("[\\\\*()]", "\\\\$0");
    }
}
