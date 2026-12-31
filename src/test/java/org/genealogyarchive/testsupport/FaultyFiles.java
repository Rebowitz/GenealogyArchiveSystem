package org.genealogyarchive.testsupport;

import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.net.URI;
import java.nio.ByteBuffer;
import java.nio.MappedByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.channels.ReadableByteChannel;
import java.nio.channels.SeekableByteChannel;
import java.nio.channels.WritableByteChannel;
import java.nio.file.AccessMode;
import java.nio.file.CopyOption;
import java.nio.file.DirectoryStream;
import java.nio.file.FileStore;
import java.nio.file.FileSystem;
import java.nio.file.LinkOption;
import java.nio.file.OpenOption;
import java.nio.file.Path;
import java.nio.file.PathMatcher;
import java.nio.file.WatchService;
import java.nio.file.attribute.BasicFileAttributes;
import java.nio.file.attribute.FileAttribute;
import java.nio.file.attribute.FileAttributeView;
import java.nio.file.attribute.UserPrincipalLookupService;
import java.nio.file.spi.FileSystemProvider;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.stream.StreamSupport;

/**
 * The host's own files, reached through paths whose requests a test may let fail (GAS-P4-045). It stands below the code under test: a
 * failure happens within the product's own call, including its repetition. Nothing on the host is disturbed.
 */
public final class FaultyFiles extends FileSystemProvider {

    /** A request to storage. */
    public enum Request { OPEN, FORCE, DELETE, MOVE }

    /** What the request really does. */
    @FunctionalInterface
    public interface Real {
        void run() throws IOException;
    }

    /** Stands for each request; {@code file} is the real one, for a move its source. */
    @FunctionalInterface
    public interface Faults {
        void at(Request request, Path file, Real real) throws IOException;
    }

    public volatile Faults faults = (request, file, real) -> real.run();

    private final FileSystem host;
    private final FileSystemProvider provider;
    private final FileSystem seen = new Seen();

    public FaultyFiles(FileSystem host) {
        this.host = host;
        this.provider = host.provider();
    }

    /** The same place, reached through this. */
    public Path of(Path real) {
        return real == null ? null : (Path) Proxy.newProxyInstance(FaultyFiles.class.getClassLoader(), new Class<?>[] {Path.class, Reached.class},
                (proxy, method, args) -> {
                    if (method.getName().equals("reached")) {
                        return real;
                    }
                    if (method.getName().equals("getFileSystem")) {
                        return seen;
                    }
                    Object[] given = args == null ? null : args.clone();
                    for (int i = 0; given != null && i < given.length; i++) {
                        given[i] = given[i] instanceof Path p ? real(p) : given[i];
                    }
                    Object result;
                    try {
                        result = method.invoke(real, given);
                    } catch (InvocationTargetException e) {
                        throw e.getCause();
                    }
                    return result instanceof Path p ? of(p) : result instanceof Iterator<?> names ? all(names) : result;
                });
    }

    /** A path of {@link #of}. */
    private interface Reached {
        Path reached();
    }

    public static Path real(Path path) {
        return path instanceof Reached r ? r.reached() : path;
    }

    private Iterator<Path> all(Iterator<?> paths) {
        return new Iterator<>() {
            @Override
            public boolean hasNext() {
                return paths.hasNext();
            }

            @Override
            public Path next() {
                return of((Path) paths.next());
            }
        };
    }

    @Override
    public FileChannel newFileChannel(Path path, Set<? extends OpenOption> options, FileAttribute<?>... attributes) throws IOException {
        Path file = real(path);
        FileChannel[] opened = new FileChannel[1];
        faults.at(Request.OPEN, file, () -> opened[0] = provider.newFileChannel(file, options, attributes));
        return new Channel(file, opened[0]);
    }

    @Override
    public void delete(Path path) throws IOException {
        faults.at(Request.DELETE, real(path), () -> provider.delete(real(path)));
    }

    @Override
    public void move(Path source, Path target, CopyOption... options) throws IOException {
        faults.at(Request.MOVE, real(source), () -> provider.move(real(source), real(target), options));
    }

    // ---- the rest is the host's -----------------------------------------------------------------------------------------------

    @Override
    public String getScheme() {
        return "faulty";
    }

    @Override
    public FileSystem newFileSystem(URI uri, Map<String, ?> env) {
        throw new UnsupportedOperationException();
    }

    @Override
    public FileSystem getFileSystem(URI uri) {
        return seen;
    }

    @Override
    public Path getPath(URI uri) {
        throw new UnsupportedOperationException();
    }

    @Override
    public SeekableByteChannel newByteChannel(Path path, Set<? extends OpenOption> options, FileAttribute<?>... attributes) throws IOException {
        return provider.newByteChannel(real(path), options, attributes);
    }

    @Override
    public DirectoryStream<Path> newDirectoryStream(Path dir, DirectoryStream.Filter<? super Path> filter) throws IOException {
        DirectoryStream<Path> entries = provider.newDirectoryStream(real(dir), p -> filter.accept(of(p)));
        return new DirectoryStream<>() {
            @Override
            public Iterator<Path> iterator() {
                return all(entries.iterator());
            }

            @Override
            public void close() throws IOException {
                entries.close();
            }
        };
    }

    @Override
    public void createDirectory(Path dir, FileAttribute<?>... attributes) throws IOException {
        provider.createDirectory(real(dir), attributes);
    }

    @Override
    public void copy(Path source, Path target, CopyOption... options) throws IOException {
        provider.copy(real(source), real(target), options);
    }

    @Override
    public boolean isSameFile(Path a, Path b) throws IOException {
        return provider.isSameFile(real(a), real(b));
    }

    @Override
    public boolean isHidden(Path path) throws IOException {
        return provider.isHidden(real(path));
    }

    @Override
    public FileStore getFileStore(Path path) throws IOException {
        return provider.getFileStore(real(path));
    }

    @Override
    public void checkAccess(Path path, AccessMode... modes) throws IOException {
        provider.checkAccess(real(path), modes);
    }

    @Override
    public <V extends FileAttributeView> V getFileAttributeView(Path path, Class<V> type, LinkOption... options) {
        return provider.getFileAttributeView(real(path), type, options);
    }

    @Override
    public <A extends BasicFileAttributes> A readAttributes(Path path, Class<A> type, LinkOption... options) throws IOException {
        return provider.readAttributes(real(path), type, options);
    }

    @Override
    public Map<String, Object> readAttributes(Path path, String attributes, LinkOption... options) throws IOException {
        return provider.readAttributes(real(path), attributes, options);
    }

    @Override
    public void setAttribute(Path path, String attribute, Object value, LinkOption... options) throws IOException {
        provider.setAttribute(real(path), attribute, value, options);
    }

    private final class Seen extends FileSystem {
        @Override
        public FileSystemProvider provider() {
            return FaultyFiles.this;
        }

        @Override
        public void close() {
            throw new UnsupportedOperationException();
        }

        @Override
        public boolean isOpen() {
            return true;
        }

        @Override
        public boolean isReadOnly() {
            return host.isReadOnly();
        }

        @Override
        public String getSeparator() {
            return host.getSeparator();
        }

        @Override
        public Iterable<Path> getRootDirectories() {
            return StreamSupport.stream(host.getRootDirectories().spliterator(), false).map(FaultyFiles.this::of).toList();
        }

        @Override
        public Iterable<FileStore> getFileStores() {
            return host.getFileStores();
        }

        @Override
        public Set<String> supportedFileAttributeViews() {
            return host.supportedFileAttributeViews();
        }

        @Override
        public Path getPath(String first, String... more) {
            return of(host.getPath(first, more));
        }

        @Override
        public PathMatcher getPathMatcher(String pattern) {
            PathMatcher matcher = host.getPathMatcher(pattern);
            return path -> matcher.matches(real(path));
        }

        @Override
        public UserPrincipalLookupService getUserPrincipalLookupService() {
            return host.getUserPrincipalLookupService();
        }

        @Override
        public WatchService newWatchService() {
            throw new UnsupportedOperationException();
        }
    }

    /** The host's channel, except that a force may fail. */
    private final class Channel extends FileChannel {
        private final Path file;
        private final FileChannel real;

        private Channel(Path file, FileChannel real) {
            this.file = file;
            this.real = real;
        }

        @Override
        public void force(boolean metaData) throws IOException {
            faults.at(Request.FORCE, file, () -> real.force(metaData));
        }

        @Override
        public int read(ByteBuffer dst) throws IOException {
            return real.read(dst);
        }

        @Override
        public long read(ByteBuffer[] dsts, int offset, int length) throws IOException {
            return real.read(dsts, offset, length);
        }

        @Override
        public int write(ByteBuffer src) throws IOException {
            return real.write(src);
        }

        @Override
        public long write(ByteBuffer[] srcs, int offset, int length) throws IOException {
            return real.write(srcs, offset, length);
        }

        @Override
        public long position() throws IOException {
            return real.position();
        }

        @Override
        public FileChannel position(long newPosition) throws IOException {
            real.position(newPosition);
            return this;
        }

        @Override
        public long size() throws IOException {
            return real.size();
        }

        @Override
        public FileChannel truncate(long size) throws IOException {
            real.truncate(size);
            return this;
        }

        @Override
        public long transferTo(long position, long count, WritableByteChannel target) throws IOException {
            return real.transferTo(position, count, target);
        }

        @Override
        public long transferFrom(ReadableByteChannel src, long position, long count) throws IOException {
            return real.transferFrom(src, position, count);
        }

        @Override
        public int read(ByteBuffer dst, long position) throws IOException {
            return real.read(dst, position);
        }

        @Override
        public int write(ByteBuffer src, long position) throws IOException {
            return real.write(src, position);
        }

        @Override
        public MappedByteBuffer map(MapMode mode, long position, long size) throws IOException {
            return real.map(mode, position, size);
        }

        @Override
        public FileLock lock(long position, long size, boolean shared) throws IOException {
            return real.lock(position, size, shared);
        }

        @Override
        public FileLock tryLock(long position, long size, boolean shared) throws IOException {
            return real.tryLock(position, size, shared);
        }

        @Override
        protected void implCloseChannel() throws IOException {
            real.close();
        }
    }
}
