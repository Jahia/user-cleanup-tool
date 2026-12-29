import org.jahia.osgi.BundleUtils
import org.osgi.service.cm.ConfigurationAdmin

// The configuration of an LDAP directory, as it stays when the LDAP module is stopped. This server has no LDAP module.
def configuration = BundleUtils.getOsgiService(ConfigurationAdmin.class, null)
        .createFactoryConfiguration("org.jahia.services.usermanager.ldap", null)
configuration.update(new Hashtable(["uct.test": "true"]))
