package org.jahia.modules.usercleanuptool.service;

/** An external provider is not available, so its users and groups cannot be told from missing ones. */
public class ProviderUnavailableException extends Exception {

    private static final long serialVersionUID = 1L;

    public ProviderUnavailableException() {
        super("An external user or group provider is not available");
    }
}
