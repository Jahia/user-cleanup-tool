package org.jahia.modules.usercleanuptool.service;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class LogTextTest {

    @Test
    public void keepsAValueOnOneLine() {
        assertEquals("a_b__c_d_e", LogText.of("a\nb\r\nc\u0085d\u2028e"));
        assertEquals("/users/René", LogText.of("/users/René"));
        assertEquals("nothing", LogText.of(null));
    }
}
