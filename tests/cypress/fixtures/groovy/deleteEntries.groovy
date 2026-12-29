import org.jahia.services.content.JCRCallback
import org.jahia.services.content.JCRTemplate

JCRTemplate.getInstance().doExecuteWithSystemSession({ session ->
    ["/sites/systemsite/contents/FOLDER_NAME", "/groups/GROUP_NAME", "/roles/ROLE_NAME"].each {
        if (session.nodeExists(it)) {
            session.getNode(it).remove()
        }
    }
    session.save()
    return null
} as JCRCallback)
