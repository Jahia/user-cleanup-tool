package org.jahia.modules.usercleanuptool.service;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.HashSet;
import java.util.Set;
import java.util.function.Supplier;

import javax.sql.DataSource;

/**
 * The key of each external provider that this server ever used. The module external-provider keeps them in the database
 * for its identifiers, also after the provider stopped, and has no method that lists them.
 */
class RecordedProviderKeys implements Supplier<Set<String>> {

    private final Supplier<DataSource> dataSource;

    RecordedProviderKeys(Supplier<DataSource> dataSource) {
        this.dataSource = dataSource;
    }

    /** @throws IllegalStateException if the keys cannot be read */
    @Override
    public Set<String> get() {
        try (Connection connection = dataSource.get().getConnection();
                PreparedStatement statement = connection.prepareStatement("SELECT providerKey FROM jahia_external_provider_id");
                ResultSet rows = statement.executeQuery()) {
            final Set<String> keys = new HashSet<>();
            while (rows.next()) {
                keys.add(rows.getString(1));
            }
            return keys;
        } catch (SQLException e) {
            throw new IllegalStateException("Cannot read the keys of the external providers", e);
        }
    }
}
