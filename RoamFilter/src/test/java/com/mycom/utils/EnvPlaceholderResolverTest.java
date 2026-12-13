package com.mycom.utils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

class EnvPlaceholderResolverTest {

    private static final String URL_TEMPLATE =
            "${NETFLOW_DB_URL:jdbc:mysql://localhost:3306/tcweb_net?useSSL=false}";

    private final Map<String, String> env = new HashMap<>();

    private String resolve(String input) {
        return EnvPlaceholderResolver.resolve(input, env::get);
    }

    @Test
    void usesEnvironmentValueWhenSet() {
        env.put("NETFLOW_DB_USER", "netflow");
        env.put("NETFLOW_DB_URL", "jdbc:mysql://db.example:3306/tcweb_net");

        assertEquals("netflow", resolve("${NETFLOW_DB_USER:change_me}"));
        assertEquals("jdbc:mysql://db.example:3306/tcweb_net", resolve(URL_TEMPLATE));
    }

    @Test
    void fallsBackToDefaultWhenUnsetOrBlank() {
        assertEquals("jdbc:mysql://localhost:3306/tcweb_net?useSSL=false", resolve(URL_TEMPLATE));

        env.put("NETFLOW_DB_USER", "  ");
        assertEquals("change_me", resolve("${NETFLOW_DB_USER:change_me}"));
    }

    @Test
    void keepsPlaceholderWithoutValueOrDefault() {
        assertEquals("${NETFLOW_DB_USER}", resolve("${NETFLOW_DB_USER}"));
    }

    @Test
    void resolvesMultiplePlaceholdersAndSpecialCharacters() {
        env.put("DB_HOST", "mariadb");
        env.put("DB_PASSWORD", "p$ss\\word");

        assertEquals(
                "jdbc:mariadb://mariadb:3306/wlanUserData",
                resolve("jdbc:mariadb://${DB_HOST:localhost}:${DB_PORT:3306}/${DB_NAME:wlanUserData}"));
        assertEquals("p$ss\\word", resolve("${DB_PASSWORD:change_me}"));
    }

    @Test
    void leavesPlainValuesAndNullUnchanged() {
        assertEquals("jdbc:mysql://host/db", resolve("jdbc:mysql://host/db"));
        assertNull(resolve(null));
    }
}
