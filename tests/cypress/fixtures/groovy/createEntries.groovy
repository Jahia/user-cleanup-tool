import org.jahia.services.content.JCRCallback
import org.jahia.services.content.JCRTemplate
import org.jahia.services.usermanager.JahiaGroupManagerService
import org.jahia.services.usermanager.JahiaUserManagerService

import javax.jcr.PropertyType

// Creates permissions and group members of VALID_USER, and the same for users that never existed.
JCRTemplate.getInstance().doExecuteWithSystemSession({ session ->
    def folder = session.getNode("/sites/systemsite/contents").addNode("FOLDER_NAME", "jnt:contentFolder")
    ["VALID_USER", "MISSING_USER-1", "MISSING_USER-2", "MISSING_USER-3"].each {
        folder.grantRoles("u:" + it, ["reader"] as Set)
    }

    def group = JahiaGroupManagerService.getInstance().createGroup(null, "GROUP_NAME", new Properties(), false, session)
    group.addMember(JahiaUserManagerService.getInstance().lookupUser("VALID_USER", session))
    def members = group.hasNode("j:members") ? group.getNode("j:members") : group.addNode("j:members", "jnt:members")
    ["MISSING_USER-1", "MISSING_USER-2"].each {
        def reference = session.getValueFactory().createValue(UUID.randomUUID().toString(), PropertyType.WEAKREFERENCE)
        members.addNode(it, "jnt:member").setProperty("j:member", reference)
    }

    // A role that opens the administration and its user pages, without the permission of the server administrators
    def role = session.getNode("/roles").addNode("ROLE_NAME", "jnt:role")
    role.setProperty("j:roleGroup", "server-role")
    role.setProperty("j:privilegedAccess", true)
    role.setProperty("j:nodeTypes", ["rep:root"] as String[])
    role.setProperty("j:permissionNames", ["administrationAccess", "adminUsers"] as String[])
    session.save()
    return null
} as JCRCallback)
