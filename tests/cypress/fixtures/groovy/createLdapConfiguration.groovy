import org.jahia.osgi.BundleUtils
import org.jahia.osgi.FrameworkService
import org.osgi.framework.Bundle
import org.osgi.service.cm.ConfigurationAdmin

// The configuration of an LDAP directory, as it stays when the LDAP module is stopped. Some Jahia images run that module:
// it is stopped first, or it would start a provider for this configuration. deleteLdapConfiguration.groovy starts it again.
def running = FrameworkService.getBundleContext().bundles.findAll { it.symbolicName == "ldap" && it.state == Bundle.ACTIVE }
if (running) {
    System.setProperty("uct.test.stoppedBundles", running*.bundleId.join(","))
    running.each { it.stop() }
}

def configuration = BundleUtils.getOsgiService(ConfigurationAdmin.class, null)
        .createFactoryConfiguration("org.jahia.services.usermanager.ldap", null)
configuration.update(new Hashtable(["uct.test": "true"]))
