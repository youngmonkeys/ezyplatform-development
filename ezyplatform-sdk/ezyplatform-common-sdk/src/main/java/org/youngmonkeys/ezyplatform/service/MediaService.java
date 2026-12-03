/*
 * Copyright 2022 youngmonkeys.org
 * 
 * Licensed under the ezyplatform, Version 1.0.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 * 
 *     https://youngmonkeys.org/licenses/ezyplatform-1.0.0.txt
 * 
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
*/

package org.youngmonkeys.ezyplatform.service;

import com.tvd12.ezyfox.security.EzySHA256;
import org.youngmonkeys.ezyplatform.data.ImageSize;
import org.youngmonkeys.ezyplatform.entity.MediaType;
import org.youngmonkeys.ezyplatform.entity.UploadFrom;
import org.youngmonkeys.ezyplatform.model.AddMediaModel;
import org.youngmonkeys.ezyplatform.model.MediaModel;
import org.youngmonkeys.ezyplatform.model.MediaNameModel;
import org.youngmonkeys.ezyplatform.model.MediaTitleModel;
import org.youngmonkeys.ezyplatform.model.ReplaceMediaModel;
import org.youngmonkeys.ezyplatform.model.SimpleMediaModel;
import org.youngmonkeys.ezyplatform.model.UpdateMediaModel;

import java.io.File;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static com.tvd12.ezyfox.io.EzyStrings.EMPTY_STRING;
import static com.tvd12.ezyfox.io.EzyStrings.isBlank;
import static org.youngmonkeys.ezyplatform.constant.CommonConstants.NULL_STRING;
import static org.youngmonkeys.ezyplatform.constant.CommonConstants.ZERO_LONG;

@SuppressWarnings("MethodCount")
public interface MediaService {

    default MediaModel addMedia(
        AddMediaModel model
    ) {
        return addMedia(
            UploadFrom.ADMIN.toString(),
            model
        );
    }

    MediaModel addMedia(
        String uploadFrom,
        AddMediaModel model
    );

    MediaModel updateMedia(
        long mediaId,
        UpdateMediaModel model
    );

    MediaModel replaceMedia(
        ReplaceMediaModel model
    );

    void updateMediaOwnerUserIdIfExists(
        long mediaId,
        long ownerUserId
    );

    MediaModel updateMediaStatus(
        long mediaId,
        String status
    );

    MediaModel updateMediaPublicIfExists(
        long mediaId,
        boolean isPublic
    );

    void updateMediasPublicIfExists(
        Collection<Long> mediaIds,
        boolean isPublic
    );

    default void saveMediaDurationInSeconds(
        long mediaId,
        BigDecimal duration
    ) {
        saveMediaDurationInMinutes(
            mediaId,
            duration != null
                ? duration.divide(
                    BigDecimal.valueOf(60),
                    2,
                    RoundingMode.HALF_UP
                )
                : BigDecimal.ZERO
        );
    }

    void saveMediaDurationInMinutes(
        long mediaId,
        BigDecimal duration
    );

    void saveMediaSlugIfNotExists(
        long mediaId,
        String slug
    );

    void saveMediaOriginalSizeFileNameIfNotExists(
        long mediaId,
        String originalSizeFileName
    );

    void saveMediaReplacedFileNameIfNotExists(
        long mediaId,
        String replacedFileName
    );

    void saveMediaOriginalNameMetaIfNotExists(
        long mediaId,
        String originalName
    );

    void saveMediaPaymentRequired(
        long mediaId,
        boolean paymentRequired
    );

    void saveMediaAccessToOwnerOnly(
        long mediaId,
        boolean accessToOwnerOnly
    );

    MediaModel removeMedia(long mediaId);

    MediaModel removeMedia(
        long byAdminId,
        long byUserId,
        String mediaName
    );

    void removeMediaPermanently(long mediaId);

    MediaModel getMediaById(long mediaId);

    MediaNameModel getMediaNameById(
        long mediaId
    );

    default SimpleMediaModel getSimpleMediaModelById(
        long mediaId
    ) {
        return SimpleMediaModel.fromMediaModel(
            getMediaById(mediaId)
        );
    }

    default MediaModel getMediaByName(String mediaName) {
        return getMediaByName(
            ZERO_LONG,
            ZERO_LONG,
            mediaName
        );
    }

    MediaModel getMediaByName(
        long byAdminId,
        long byUserId,
        String mediaName
    );

    long getMediaIdByNameOrOriginalName(
        String mediaName
    );

    long getMediaIdByNameOrOriginalNameAndOwnerAdminId(
        String mediaName,
        long ownerAdminId
    );

    long getMediaIdByNameOrOriginalNameAndOwnerUserId(
        String mediaName,
        long ownerUserId
    );

    boolean containsMedia(long mediaId);

    boolean containsMedia(String mediaName);

    List<String> getAllMediaTypes();

    List<String> getAllMediaStatuses();

    default List<MediaModel> getMediaListByIds(
        Collection<Long> mediaIds
    ) {
        Map<Long, MediaModel> mediaMap = getMediaMapByIds(mediaIds);
        return mediaIds.stream()
            .map(mediaMap::get)
            .filter(Objects::nonNull)
            .collect(Collectors.toList());
    }

    List<MediaNameModel> getMediaNameListByIds(
        Collection<Long> mediaIds
    );

    Map<Long, MediaModel> getMediaMapByIds(
        Collection<Long> mediaIds
    );

    Map<Long, MediaNameModel> getMediaNameMapByIds(
        Collection<Long> mediaIds
    );

    Map<Long, MediaTitleModel> getMediaTitleMapByIds(
        Collection<Long> mediaIds
    );

    long getMediaFileLength(
        MediaType mediaType,
        String mediaName
    );

    long getMediaFileLengthOrNegative(
        MediaType mediaType,
        String mediaName
    );

    long getMediaFileLengthOrZero(File mediaFile);

    ImageSize getMediaImageSize(
        long mediaId
    ) throws IOException;

    ImageSize getMediaImageSize(
        String imageName,
        MediaType mediaType
    ) throws IOException;

    default ImageSize getMediaImageSize(
        String imageName
    ) throws IOException {
        return getMediaImageSize(imageName, MediaType.IMAGE);
    }

    ImageSize getMediaImageSizeOrNull(
        String imageName,
        MediaType mediaType
    );

    ImageSize getMediaImageSizeOrDefault(
        File mediaFile
    );

    default String generateMediaFileName() {
        return generateMediaFileName(EMPTY_STRING, NULL_STRING);
    }

    default String generateMediaFileName(
        String submittedFileName,
        String extension
    ) {
        String uniqueFileName = EzySHA256.cryptUtfToLowercase(
            submittedFileName
                + UUID.randomUUID()
        );
        return isBlank(extension)
            ? uniqueFileName
            : uniqueFileName + "." + extension;
    }

    default BigDecimal getMediaDurationInSeconds(
        long mediaId
    ) {
        BigDecimal minutes = getMediaDurationInMinutes(mediaId);
        return minutes != null
            ? minutes.multiply(BigDecimal.valueOf(60))
            : BigDecimal.ZERO;
    }

    default Map<Long, BigDecimal> getMediaDurationInSecondsByIds(
        Collection<Long> mediaIds
    ) {
        return getMediaDurationInMinutesByIds(mediaIds)
            .entrySet()
            .stream()
            .collect(
                Collectors.toMap(
                    Map.Entry::getKey,
                    e -> e.getValue().multiply(BigDecimal.valueOf(60))
                )
            );
    }

    BigDecimal getMediaDurationInMinutes(long mediaId);

    Map<Long, BigDecimal> getMediaDurationInMinutesByIds(
        Collection<Long> mediaIds
    );

    long getOwnerAdminIdByMediaId(long mediaId);

    long getOwnerAdminIdByMediaName(String mediaName);

    long getOwnerUserIdByMediaId(long mediaId);

    long getOwnerUserIdByMediaName(String mediaName);

    String getOriginalSizeFileNameByMediaId(long mediaId);

    Map<Long, String> getOriginalSizeFileNameMapByMediaIds(
        Collection<Long> mediaIds
    );

    long getUpdatedAtByMediaName(String mediaName);

    boolean isPaymentRequiredByMediaId(long mediaId);

    boolean isAccessToOwnerOnlyByMediaId(long mediaId);

    Set<Long> getAccessToOwnerOnlyMediaIds(
        Collection<Long> mediaIds
    );
}
