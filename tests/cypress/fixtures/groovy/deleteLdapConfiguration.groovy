import org.jahia.osgi.BundleUtils
import org.jahia.osgi.FrameworkService
import org.osgi.service.cm.ConfigurationAdmin

BundleUtils.getOsgiService(ConfigurationAdmin.class, null).listConfigurations("(uct.test=true)")?.each { it.delete() }

// The modules that createLdapConfiguration.groovy stopped, only after the configuration is gone
System.clearProperty("uct.test.stoppedBundles")?.split(",")?.each {
    FrameworkService.getBundleContext().getBundle(it as long)?.start()
}
