package org.jahia.modules.usercleanuptool.service;

/** Keeps a value that comes from a request or from the repository on one line of the log. */
final class LogText {

    private LogText() {
    }

    static String of(String value) {
        return value == null ? "nothing" : value.replaceAll("[\\p{Cntrl}\\u0080-\\u009f\\u2028\\u2029]", "_");
    }
}
