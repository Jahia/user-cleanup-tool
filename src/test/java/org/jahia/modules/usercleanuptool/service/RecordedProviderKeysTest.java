package org.jahia.modules.usercleanuptool.service;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.HashSet;

import javax.sql.DataSource;

import org.junit.Test;

public class RecordedProviderKeysTest {

    private final DataSource dataSource = mock(DataSource.class);

    @Test
    public void readsTheKeysAndClosesTheConnection() throws Exception {
        Connection connection = mock(Connection.class);
        PreparedStatement statement = mock(PreparedStatement.class);
        ResultSet rows = mock(ResultSet.class);
        when(dataSource.getConnection()).thenReturn(connection);
        when(connection.prepareStatement(anyString())).thenReturn(statement);
        when(statement.executeQuery()).thenReturn(rows);
        when(rows.next()).thenReturn(true, true, false);
        when(rows.getString(1)).thenReturn("ldap.users", "ldap.groups");

        assertEquals(new HashSet<>(Arrays.asList("ldap.users", "ldap.groups")), new RecordedProviderKeys(() -> dataSource).get());
        verify(connection).close();
    }

    @Test
    public void failsWhenTheTableCannotBeRead() throws Exception {
        when(dataSource.getConnection()).thenThrow(new SQLException("unreadable"));

        final RecordedProviderKeys keys = new RecordedProviderKeys(() -> dataSource);

        assertThrows(IllegalStateException.class, keys::get);
    }
}
