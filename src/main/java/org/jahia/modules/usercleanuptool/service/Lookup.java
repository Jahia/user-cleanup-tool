package org.jahia.modules.usercleanuptool.service;

import java.util.Objects;

import javax.jcr.RepositoryException;

import org.jahia.modules.usercleanuptool.service.DeletionResult.Status;
import org.jahia.services.content.JCRNodeWrapper;

/** What a check found for one entry: an orphan, or the reason not to delete it. */
final class Lookup {

    private final String path;
    private final EntryKind kind;
    private final String reference;
    private final Status refusal;

    private Lookup(String path, EntryKind kind, String reference, Status refusal) {
        this.path = path;
        this.kind = kind;
        this.reference = reference;
        this.refusal = refusal;
    }

    static Lookup orphan(String path, EntryKind kind, String reference) {
        return new Lookup(path, kind, reference, null);
    }

    static Lookup refused(String path, Status refusal) {
        return new Lookup(path, null, null, refusal);
    }

    Lookup refusedFor(Status reason) {
        return refused(path, reason);
    }

    boolean isOrphan() {
        return refusal == null;
    }

    /** Whether the node is still the entry that was checked, with the same reference. */
    boolean isAbout(JCRNodeWrapper node) throws RepositoryException {
        return kind != null && kind.matches(node) && Objects.equals(reference, kind.getReference(node));
    }

    String getPath() {
        return path;
    }

    EntryKind getKind() {
        return kind;
    }

    String getReference() {
        return reference;
    }

    Status getRefusal() {
        return refusal;
    }
}
