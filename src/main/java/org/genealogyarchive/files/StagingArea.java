package org.genealogyarchive.files;

import org.genealogyarchive.platform.SafeFiles;
import org.genealogyarchive.platform.WindowsTrustedChain;

import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.file.DirectoryStream;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermission;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.Set;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * The installation-local staging directory where uploads are received before the worker promotes
 * them into a Storage Volume (Phase 2 plan, deviation 1). Staged files are temporaries, never
 * archival originals: each is named by the operation that owns it ({@code <operation-id>.part}).
 * <p>
 * The directory must be a plain directory accessible only to the service accounts and
 * administrators. On POSIX hosts a missing directory is created owner-only; an existing directory
 * with group-write or any "other" access is refused, visibly.
 */
public final class StagingArea {

    private static final String SUFFIX = ".part";

    private static final Set<PosixFilePermission> OWNER_ONLY = EnumSet.of(PosixFilePermission.OWNER_READ,
            PosixFilePermission.OWNER_WRITE, PosixFilePermission.OWNER_EXECUTE);

    private final Path dir;

    public StagingArea(Path dir) {
        this.dir = dir.toAbsolutePath().normalize();
    }

    public Path directory() {
        return dir;
    }

    /**
     * Checks that staging is usable and protected, creating it (owner-only) if missing.
     *
     * @throws StagingUnavailableException describing the problem
     */
    public void verify() {
        try {
            Path parent = dir.getParent();
            // Existence only (a link here is refused, with its reason, by the protected-parent check below).
            if (parent == null || !Files.isDirectory(parent)) {
                throw new StagingUnavailableException("the staging directory's parent does not exist");
            }
            // D4-40 FP-10 (GAS-P4-008): the protected-parent premise, enforced before creation and before every use. Only
            // this process's account, root or the administrators can then replace the staging directory, so neither the
            // create-to-chmod interval nor the validate-to-use interval admits an unauthorized substitution.
            List<String> parentProblems = SafeFiles.protectedParentProblems(parent);
            if (!parentProblems.isEmpty()) {
                throw new StagingUnavailableException("the staging directory's parent is not protected ("
                        + String.join("; ", parentProblems) + ")");
            }
            boolean posix = dir.getFileSystem().supportedFileAttributeViews().contains("posix");
            WindowsTrustedChain.Check preCreation = null;
            if (!posix && !Files.exists(dir, LinkOption.NOFOLLOW_LINKS)) {
                // D4-41 CP-04 (GAS-P4-008): the Windows trusted-chain rule (supported SIDs only; ownership, replacement
                // and, while the directory is missing, creation authority over the whole chain). The directory itself
                // and the chain are checked again below, on every use.
                preCreation = WindowsTrustedChain.check(dir);
                List<String> chain = preCreation.problems();
                if (!chain.isEmpty()) {
                    throw new StagingUnavailableException("the staging directory's chain is not protected for the supported "
                            + "accounts (" + String.join("; ", chain) + ")"
                            + (Files.exists(dir, LinkOption.NOFOLLOW_LINKS) ? "" : "; it must be created by the installer"));
                }
            }
            if (!Files.exists(dir, LinkOption.NOFOLLOW_LINKS)) {
                try {
                    if (posix) {
                        // GAS-P4-008: owner-only from the moment it exists (the umask can only remove bits from 0700).
                        Files.createDirectory(dir, PosixFilePermissions.asFileAttribute(OWNER_ONLY));
                        Files.setPosixFilePermissions(dir, OWNER_ONLY); // restores owner bits a umask removed; never broader
                    } else {
                        Files.createDirectory(dir); // Windows: the parent's ACL is inherited and validated below
                    }
                } catch (FileAlreadyExistsException concurrentCreation) {
                    // GAS-P4-008: another first-use caller created it after our check. Not assumed safe: whatever is now
                    // at the path is validated below exactly like a pre-existing directory (link, type, access).
                }
            }
            if (SafeFiles.isLinkOrReparsePoint(dir)) {
                throw new StagingUnavailableException("the staging directory is a link or junction");
            }
            SafeFiles.requirePlainDirectory(dir);
            List<String> owner = SafeFiles.ownerProblems(dir); // POSIX: a planted directory (another user's) is refused
            if (!owner.isEmpty()) {
                throw new StagingUnavailableException("the staging directory has an unexpected owner (" + String.join("; ", owner) + ")");
            }
            if (!posix) {
                WindowsTrustedChain.Check post = WindowsTrustedChain.check(dir); // now the directory itself: no untrusted write right
                List<String> chain = new java.util.ArrayList<>(post.problems());
                if (preCreation != null) {
                    // D4-42 FC-03: the chain observed before creation must be the same objects with the same descriptors.
                    for (var e : preCreation.identities().entrySet()) {
                        if (!e.getValue().equals(post.identities().get(e.getKey()))) {
                            chain.add(e.getKey() + " was replaced or its descriptor changed across the creation boundary");
                        }
                    }
                }
                if (!chain.isEmpty()) {
                    throw new StagingUnavailableException("the staging directory is writable or replaceable by other "
                            + "users (" + String.join("; ", chain) + ")");
                }
            }
            List<String> problems = SafeFiles.broadAccessProblems(dir);
            if (!problems.isEmpty()) {
                throw new StagingUnavailableException("the staging directory is accessible to other users ("
                        + String.join("; ", problems) + ")");
            }
        } catch (IOException e) {
            throw new StagingUnavailableException("the staging directory cannot be used (" + e.getClass().getSimpleName() + ")");
        }
    }

    public String nameFor(UUID operationId) {
        return operationId + SUFFIX;
    }

    public Path fileFor(UUID operationId) {
        return dir.resolve(nameFor(operationId));
    }

    /** Creates the staged file for an operation, exclusively. */
    public FileChannel create(UUID operationId) throws IOException {
        return SafeFiles.createExclusive(fileFor(operationId));
    }

    /**
     * The staged file of an operation, after checking it is a plain regular file directly inside the
     * staging directory (the worker's re-validation before promotion).
     */
    public Optional<Path> existing(UUID operationId) throws IOException {
        Path file = fileFor(operationId);
        // V0019 audit: only "no such file" means no staged upload; an unreadable one is an error, never "gone".
        try {
            Files.readAttributes(file, java.nio.file.attribute.BasicFileAttributes.class, java.nio.file.LinkOption.NOFOLLOW_LINKS);
        } catch (java.nio.file.NoSuchFileException e) {
            return Optional.empty();
        }
        SafeFiles.requirePlainDirectory(dir);
        SafeFiles.requirePlainFile(file);
        return Optional.of(file);
    }

    /** Deletes an operation's staged file if present. @return true if it is gone afterwards */
    public boolean delete(UUID operationId) throws IOException {
        Path file = fileFor(operationId);
        if (!Files.exists(file, java.nio.file.LinkOption.NOFOLLOW_LINKS)) {
            return true;
        }
        SafeFiles.withSharingRetry(() -> Files.deleteIfExists(file));
        try {
            Files.readAttributes(file, java.nio.file.attribute.BasicFileAttributes.class, java.nio.file.LinkOption.NOFOLLOW_LINKS);
            return false;
        } catch (java.nio.file.NoSuchFileException e) {
            return true;
        }
    }

    /** Names of everything in the staging directory (for leftover detection). */
    public List<String> list() throws IOException {
        List<String> names = new ArrayList<>();
        if (!Files.isDirectory(dir)) {
            return names;
        }
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(dir)) {
            for (Path p : stream) {
                names.add(p.getFileName().toString());
            }
        }
        return names;
    }

    /** Parses an operation ID from a staged file name, if it is one. */
    public static Optional<UUID> operationOf(String name) {
        if (!name.endsWith(SUFFIX)) {
            return Optional.empty();
        }
        try {
            return Optional.of(UUID.fromString(name.substring(0, name.length() - SUFFIX.length())));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    /** Staging cannot be used safely. */
    public static final class StagingUnavailableException extends RuntimeException {
        public StagingUnavailableException(String message) {
            super("File ingestion is unavailable: " + message + ".");
        }
    }
}
