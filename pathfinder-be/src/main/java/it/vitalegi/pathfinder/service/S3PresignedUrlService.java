package it.vitalegi.pathfinder.service;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;

import java.time.Duration;

@ApplicationScoped
public class S3PresignedUrlService {

    @Inject
    S3Presigner presigner;

    @ConfigProperty(name = "pathfinder.s3.bucket-name")
    String bucketName;

    @ConfigProperty(name = "pathfinder.s3.presign-duration", defaultValue = "PT72H")
    Duration presignDuration;

    public String presign(String storagePath) {
        var getObjectRequest = GetObjectRequest.builder() //
                .bucket(bucketName) //
                .key(storagePath) //
                .build();

        var presignRequest = GetObjectPresignRequest.builder() //
                .signatureDuration(presignDuration) //
                .getObjectRequest(getObjectRequest) //
                .build();

        return presigner.presignGetObject(presignRequest).url().toString();
    }
}