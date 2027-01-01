package judgels.core.fs.aws;

import com.google.common.collect.ImmutableList;
import com.google.common.collect.Lists;
import com.google.common.collect.Sets;
import java.io.File;
import java.io.InputStream;
import java.net.URLConnection;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import judgels.core.fs.FileInfo;
import judgels.core.fs.FileSystem;
import judgels.core.fs.NaturalFilenameComparator;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.NoSuchBucketException;
import software.amazon.awssdk.services.s3.model.S3Exception;
import software.amazon.awssdk.services.s3.model.S3Object;

public final class AwsFileSystem implements FileSystem {
    private final S3Client s3;
    private final String bucketName;

    public AwsFileSystem(AwsConfiguration config, AwsFsConfiguration fsConfig) {
        this.s3 = S3Client.builder()
                .region(Region.of(config.getS3BucketRegionId()))
                .credentialsProvider(StaticCredentialsProvider.create(
                        AwsBasicCredentials.create(config.getAccessKey(), config.getSecretKey())))
                .build();

        this.bucketName = fsConfig.getS3BucketName();
        if (!bucketExists()) {
            s3.createBucket(req -> req.bucket(bucketName));
        }
    }

    @Override
    public void createDirectory(Path dirPath) {
        throw new UnsupportedOperationException();
    }

    @Override
    public boolean directoryExists(Path dirPath) {
        throw new UnsupportedOperationException();
    }

    @Override
    public void copyDirectory(Path srcPath, Path destPath) {
        throw new UnsupportedOperationException();
    }

    @Override
    public void createFile(Path filePath) {
        throw new UnsupportedOperationException();
    }

    @Override
    public void removeFile(Path filePath) {
        throw new UnsupportedOperationException();
    }

    @Override
    public File getFile(Path filePath) {
        throw new UnsupportedOperationException();
    }

    @Override
    public void uploadPublicFile(Path filePath, InputStream content) {
        throw new UnsupportedOperationException();
    }

    @Override
    public String getPublicFileUrl(Path filePath) {
        throw new UnsupportedOperationException();
    }

    @Override
    public void uploadPrivateFile(Path filePath, InputStream content) {
        throw new UnsupportedOperationException();
    }

    @Override
    public String getPrivateFileUrl(Path filePath) {
        throw new UnsupportedOperationException();
    }

    @Override
    public void uploadZippedFiles(Path dirPath, InputStream content) {
        throw new UnsupportedOperationException();
    }

    @Override
    public List<FileInfo> listDirectoriesInDirectory(Path dirPath) {
        String prefix = toPrefix(dirPath);

        Set<String> seenDirectoryNames = Sets.newHashSet();
        ImmutableList.Builder<FileInfo> fileInfos = ImmutableList.builder();
        for (S3Object object : listObjects(prefix)) {
            String key = object.key().substring(prefix.length());
            if (key.endsWith(File.separator) || !key.contains(File.separator)) {
                continue;
            }
            key = key.substring(0, key.lastIndexOf(File.separator));
            if (key.contains(File.separator) || seenDirectoryNames.contains(key)) {
                continue;
            }

            seenDirectoryNames.add(key);
            fileInfos.add(new FileInfo.Builder()
                    .name(key)
                    .size(object.size())
                    .lastModifiedTime(object.lastModified())
                    .build());
        }
        return fileInfos.build();
    }

    @Override
    public List<FileInfo> listFilesInDirectory(Path dirPath) {
        String prefix = toPrefix(dirPath);

        List<FileInfo> fileInfos = Lists.newArrayList();
        for (S3Object object : listObjects(prefix)) {
            String key = object.key().substring(prefix.length());
            if (key.contains(File.separator)) {
                continue;
            }

            fileInfos.add(new FileInfo.Builder()
                    .name(key)
                    .size(object.size())
                    .lastModifiedTime(object.lastModified())
                    .build());
        }

        Comparator<String> comparator = new NaturalFilenameComparator();
        fileInfos.sort((FileInfo f1, FileInfo f2) -> comparator.compare(f1.getName(), f2.getName()));
        return ImmutableList.copyOf(fileInfos);
    }

    @Override
    public void writeByteArrayToFile(Path filePath, byte[] content) {
        String key = filePath.toString();
        String contentType = URLConnection.guessContentTypeFromName(key);

        s3.putObject(req -> req.bucket(bucketName).key(key).contentType(contentType), RequestBody.fromBytes(content));
    }

    @Override
    public byte[] readByteArrayFromFile(Path filePath) {
        return s3.getObjectAsBytes(req -> req.bucket(bucketName).key(filePath.toString())).asByteArray();
    }

    private boolean bucketExists() {
        try {
            s3.headBucket(req -> req.bucket(bucketName));
            return true;
        } catch (NoSuchBucketException e) {
            return false;
        } catch (S3Exception e) {
            // The credentials may be allowed to use the objects in the bucket, but not to look at the bucket itself.
            if (e.statusCode() == 403) {
                return true;
            }
            throw e;
        }
    }

    private static String toPrefix(Path dirPath) {
        String prefix = dirPath.toString();
        return prefix.isEmpty() ? prefix : prefix + File.separator;
    }

    private List<S3Object> listObjects(String prefix) {
        return s3.listObjectsV2(req -> req.bucket(bucketName).prefix(prefix)).contents();
    }
}
