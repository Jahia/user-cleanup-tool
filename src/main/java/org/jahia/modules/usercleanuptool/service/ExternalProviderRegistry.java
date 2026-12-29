package org.jahia.modules.usercleanuptool.service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

import javax.jcr.RepositoryException;

import org.jahia.services.content.JCRSessionWrapper;
import org.jahia.services.content.JCRStoreProvider;
import org.jahia.services.content.JCRTemplate;
import org.jahia.services.sites.JahiaSitesService;
import org.jahia.services.usermanager.JahiaGroupManagerService;
import org.jahia.services.usermanager.JahiaUserManagerService;

/** Reads the external user and group providers, of the server and of each site. A stopped provider is not known. */
class ExternalProviderRegistry {

    private static final String DEFAULT_PROVIDER_KEY = "default";

    private final JCRTemplate template;
    private final JahiaUserManagerService users;
    private final JahiaGroupManagerService groups;
    private final JahiaSitesService sites;

    ExternalProviderRegistry(JCRTemplate template, JahiaUserManagerService users, JahiaGroupManagerService groups, JahiaSitesService sites) {
        this.template = template;
        this.users = users;
        this.groups = groups;
        this.sites = sites;
    }

    List<ExternalProvider> getProviders() throws RepositoryException {
        return template.doExecuteWithSystemSession(this::readProviders);
    }

    boolean areAllAvailable() throws RepositoryException {
        return getProviders().stream().allMatch(ExternalProvider::isAvailable);
    }

    private List<ExternalProvider> readProviders(JCRSessionWrapper session) throws RepositoryException {
        final List<String> siteKeys = new ArrayList<>(Collections.singletonList(null)); // null: the server itself
        siteKeys.addAll(sites.getSitesNames());

        final List<ExternalProvider> found = new ArrayList<>();
        for (String siteKey : siteKeys) {
            found.addAll(external(ExternalProvider.Type.USER, users.getProviderList(siteKey, session)));
        }
        for (String siteKey : siteKeys) {
            found.addAll(external(ExternalProvider.Type.GROUP, groups.getProviderList(siteKey, session)));
        }
        return found;
    }

    private static List<ExternalProvider> external(ExternalProvider.Type type, List<JCRStoreProvider> providers) {
        return providers.stream()
                .filter(provider -> !DEFAULT_PROVIDER_KEY.equals(provider.getKey()))
                .map(provider -> new ExternalProvider(type, provider.getKey(), provider.getMountPoint(), provider.isAvailable()))
                .collect(Collectors.toList());
    }
}
