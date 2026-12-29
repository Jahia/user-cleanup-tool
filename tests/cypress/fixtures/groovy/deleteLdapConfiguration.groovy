import org.jahia.osgi.BundleUtils
import org.osgi.service.cm.ConfigurationAdmin

BundleUtils.getOsgiService(ConfigurationAdmin.class, null).listConfigurations("(uct.test=true)")?.each { it.delete() }
