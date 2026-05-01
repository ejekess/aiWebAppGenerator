package com.ljy.blankcodefather.service.cover;

import cn.hutool.core.util.StrUtil;
import com.ljy.blankcodefather.config.CosClientProperties;
import com.ljy.blankcodefather.exception.BusinessException;
import com.ljy.blankcodefather.exception.ErrorCode;
import com.qcloud.cos.COSClient;
import com.qcloud.cos.ClientConfig;
import com.qcloud.cos.auth.BasicCOSCredentials;
import com.qcloud.cos.auth.COSCredentials;
import com.qcloud.cos.model.ObjectMetadata;
import com.qcloud.cos.model.PutObjectRequest;
import com.qcloud.cos.region.Region;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * 腾讯云 COS 封面上传服务。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CosCoverStorageService {

    private final CosClientProperties cosClientProperties;

    /**
     * 上传封面图片至 COS
     * @param imagePath
     * @param appId
     * @param deployKey
     * @return
     */
    public String uploadCover(Path imagePath, Long appId, String deployKey) {
        // 配置校验
        validateConfig();

        String objectKey = buildObjectKey(appId, deployKey, imagePath);
        COSClient cosClient = createCosClient();


        try (InputStream inputStream = Files.newInputStream(imagePath)) {
            ObjectMetadata metadata = new ObjectMetadata();
            metadata.setContentLength(Files.size(imagePath));
            metadata.setContentType("image/jpeg");

            PutObjectRequest putObjectRequest = new PutObjectRequest(
                    cosClientProperties.getBucket(),
                    objectKey,
                    inputStream,
                    metadata
            );
            cosClient.putObject(putObjectRequest);

            String coverUrl = buildAccessUrl(objectKey);
            log.info("封面上传成功 | appId: {}, deployKey: {}, coverUrl: {}", appId, deployKey, coverUrl);
            return coverUrl;
        } catch (Exception e) {
            log.error("封面上传失败 | appId: {}, deployKey: {}, image: {}", appId, deployKey, imagePath, e);
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "封面上传失败");
        } finally {
            cosClient.shutdown();
        }
    }


    /**
     * 创建 COS 客户端。
     */
    private COSClient createCosClient() {
        COSCredentials credentials = new BasicCOSCredentials(
                cosClientProperties.getSecretId(),
                cosClientProperties.getSecretKey()
        );
        ClientConfig clientConfig = new ClientConfig(new Region(cosClientProperties.getRegion()));
        return new COSClient(credentials, clientConfig);
    }

    private void validateConfig() {
        if (StrUtil.hasBlank(
                cosClientProperties.getHost(),
                cosClientProperties.getSecretId(),
                cosClientProperties.getSecretKey(),
                cosClientProperties.getRegion(),
                cosClientProperties.getBucket()
        )) {
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "COS 配置不完整，无法上传封面");
        }
    }

    /**
     * 给当前应用的封面图，生成一个唯一的 COS 文件路径
     * @param appId
     * @param deployKey
     * @param imagePath
     * @return
     */

    private String buildObjectKey(Long appId, String deployKey, Path imagePath) {

        // StrUtil.removeSuffix(..., "/")
        //把末尾多余的 / 去掉，避免后面拼路径时变成 app-cover//123/...
        String safeCoverDir = StrUtil.removeSuffix(StrUtil.blankToDefault(cosClientProperties.getCoverDir(), "app-cover"), "/");
        long timestamp = System.currentTimeMillis();

        // 获取文件后缀名
        String suffix = getSuffix(imagePath);
        return String.format("%s/%s/%s-%s.%s", safeCoverDir, appId, deployKey, timestamp, suffix);
    }



    /**
     根据 COS 文件路径，拼出一个可访问的公网 URL
     * 比如：
     *
     * host = https://xxx.cos.ap-shanghai.myqcloud.com
     * objectKey = app-cover/123/abc.jpg
     * 最终得到：
     *
     * https://xxx.cos.ap-shanghai.myqcloud.com/app-cover/123/abc.jpg
     * @param objectKey
     * @return
     */
    private String buildAccessUrl(String objectKey) {
        return StrUtil.removeSuffix(cosClientProperties.getHost(), "/") + "/" + StrUtil.removePrefix(objectKey, "/");
    }

    private String getSuffix(Path imagePath) {
        String fileName = imagePath.getFileName().toString();
        int index = fileName.lastIndexOf('.');
        if (index < 0 || index == fileName.length() - 1) {
            return "jpg";
        }
        return fileName.substring(index + 1);
    }
}
