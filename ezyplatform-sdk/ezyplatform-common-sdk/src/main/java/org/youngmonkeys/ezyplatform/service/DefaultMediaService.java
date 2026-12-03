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

import com.tvd12.ezyfox.io.EzyStrings;
import lombok.AllArgsConstructor;
import org.youngmonkeys.ezyplatform.converter.DefaultEntityToModelConverter;
import org.youngmonkeys.ezyplatform.converter.DefaultModelToEntityConverter;
import org.youngmonkeys.ezyplatform.converter.DefaultResultToModelConverter;
import org.youngmonkeys.ezyplatform.data.ImageSize;
import org.youngmonkeys.ezyplatform.entity.Media;
import org.youngmonkeys.ezyplatform.entity.MediaStatus;
import org.youngmonkeys.ezyplatform.entity.MediaType;
import org.youngmonkeys.ezyplatform.exception.MediaNotFoundException;
import org.youngmonkeys.ezyplatform.exception.ResourceNotFoundException;
import org.youngmonkeys.ezyplatform.io.ImageProxy;
import org.youngmonkeys.ezyplatform.manager.FileSystemManager;
import org.youngmonkeys.ezyplatform.model.AddMediaModel;
import org.youngmonkeys.ezyplatform.model.MediaModel;
import org.youngmonkeys.ezyplatform.model.MediaNameModel;
import org.youngmonkeys.ezyplatform.model.MediaTitleModel;
import org.youngmonkeys.ezyplatform.model.ReplaceMediaModel;
import org.youngmonkeys.ezyplatform.model.UniqueDataModel;
import org.youngmonkeys.ezyplatform.model.UpdateMediaModel;
import org.youngmonkeys.ezyplatform.repo.MediaRepository;
import org.youngmonkeys.ezyplatform.result.IdResult;
import org.youngmonkeys.ezyplatform.result.MediaNameResult;
import org.youngmonkeys.ezyplatform.result.MediaTitleResult;
import org.youngmonkeys.ezyplatform.result.StatusResult;
import org.youngmonkeys.ezyplatform.result.TypeResult;
import org.youngmonkeys.ezyplatform.result.UpdatedAtValueResult;

import java.io.File;
import java.math.BigDecimal;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import static com.tvd12.ezyfox.io.EzyStrings.isNotBlank;
import static org.youngmonkeys.ezyplatform.constant.CommonConstants.DELETED;
import static org.youngmonkeys.ezyplatform.constant.CommonConstants.META_KEY_ACCESS_TO_OWNER_ONLY;
import static org.youngmonkeys.ezyplatform.constant.CommonConstants.META_KEY_DURATION_IN_MINUTES;
import static org.youngmonkeys.ezyplatform.constant.CommonConstants.META_KEY_ORIGINAL_NAME;
import static org.youngmonkeys.ezyplatform.constant.CommonConstants.META_KEY_ORIGINAL_SIZE_FILE_NAME;
import static org.youngmonkeys.ezyplatform.constant.CommonConstants.META_KEY_PAYMENT_REQUIRED;
import static org.youngmonkeys.ezyplatform.constant.CommonConstants.META_KEY_REPLACED_FILE_NAME;
import static org.youngmonkeys.ezyplatform.constant.CommonConstants.META_KEY_SLUG;
import static org.youngmonkeys.ezyplatform.constant.CommonConstants.ZERO_LONG;
import static org.youngmonkeys.ezyplatform.constant.CommonTableNames.TABLE_NAME_MEDIA;
import static org.youngmonkeys.ezyplatform.result.UpdatedAtValueResult.updatedAtOrNull;

@AllArgsConstructor
@SuppressWarnings("MethodCount")
public class DefaultMediaService implements MediaService {

    private final FileSystemManager fileSystemManager;
    private final DataMetaService dataMetaService;
    private final UniqueDataService uniqueDataService;
    private final MediaRepository mediaRepository;
    private final DefaultEntityToModelConverter entityToModelConverter;
    private final DefaultModelToEntityConverter modelToEntityConverter;
    private final DefaultResultToModelConverter resultToModelConverter;

    @Override
    public MediaModel addMedia(
        String uploadFrom,
        AddMediaModel model
    ) {
        Media entity = modelToEntityConverter.toEntity(
            model,
            uploadFrom
        );
        mediaRepository.save(entity);
        long mediaId = entity.getId();
        if (model.isSaveDuration()) {
            saveMediaDurationInMinutes(
                mediaId,
                model.getDurationInMinutes()
            );
        }
        return entityToModelConverter.toModel(entity);
    }

    @Override
    public MediaModel updateMedia(
        long mediaId,
        UpdateMediaModel model
    ) {
        Media entity = mediaRepository.findById(mediaId);
        if (entity == null) {
            throw new MediaNotFoundException(mediaId);
        }
        modelToEntityConverter.mergeToEntity(model, entity);
        mediaRepository.save(entity);
        mediaId = entity.getId();
        if (model.isUpdatePaymentRequired()) {
            saveMediaPaymentRequired(
                mediaId,
                model.isPaymentRequired()
            );
        }
        saveMediaAccessToOwnerOnly(
            mediaId,
            model.isAccessToOwnerOnly()
        );
        if (model.isUpdateDuration()) {
            saveMediaDurationInMinutes(
                mediaId,
                model.getDurationInMinutes()
            );
        }
        return entityToModelConverter.toModel(entity);
    }

    @Override
    public MediaModel replaceMedia(
        ReplaceMediaModel model
    ) {
        Media entity = getMediaEntityByIdOrThrow(
            model.getMediaId()
        );
        modelToEntityConverter.mergeToEntity(model, entity);
        mediaRepository.save(entity);
        return entityToModelConverter.toModel(entity);
    }

    @Override
    public void saveMediaDurationInMinutes(
        long mediaId,
        BigDecimal duration
    ) {
        uniqueDataService.saveDataMeta(
            UniqueDataModel.builder()
                .dataType(TABLE_NAME_MEDIA)
                .dataId(mediaId)
                .uniqueKey(META_KEY_DURATION_IN_MINUTES)
                .decimalValue(
                    duration != null ? duration : BigDecimal.ZERO
                )
                .build()
        );
    }

    @Override
    public void saveMediaOriginalSizeFileNameIfNotExists(
        long mediaId,
        String originalSizeFileName
    ) {
        if (isNotBlank(originalSizeFileName)) {
            dataMetaService.saveDataMetaUniqueKey(
                TABLE_NAME_MEDIA,
                mediaId,
                META_KEY_ORIGINAL_SIZE_FILE_NAME,
                originalSizeFileName
            );
        }
    }

    @Override
    public void saveMediaReplacedFileNameIfNotExists(
        long mediaId,
        String replacedFileName
    ) {
        dataMetaService.saveDataMetaIfAbsent(
            TABLE_NAME_MEDIA,
            mediaId,
            META_KEY_REPLACED_FILE_NAME,
            replacedFileName
        );
    }

    @Override
    public void saveMediaOriginalNameMetaIfNotExists(
        long mediaId,
        String originalName
    ) {
        dataMetaService.saveDataMetaIfAbsent(
            TABLE_NAME_MEDIA,
            mediaId,
            META_KEY_ORIGINAL_NAME,
            originalName
        );
    }

    @Override
    public void saveMediaSlugIfNotExists(
        long mediaId,
        String slug
    ) {
        dataMetaService.saveDataMetaIfAbsent(
            TABLE_NAME_MEDIA,
            mediaId,
            META_KEY_SLUG,
            slug
        );
    }

    @Override
    public void saveMediaPaymentRequired(
        long mediaId,
        boolean paymentRequired
    ) {
        dataMetaService.saveDataMetaUniqueKey(
            TABLE_NAME_MEDIA,
            mediaId,
            META_KEY_PAYMENT_REQUIRED,
            paymentRequired
        );
    }

    @Override
    public void saveMediaAccessToOwnerOnly(
        long mediaId,
        boolean accessToOwnerOnly
    ) {
        dataMetaService.saveDataMetaUniqueKey(
            TABLE_NAME_MEDIA,
            mediaId,
            META_KEY_ACCESS_TO_OWNER_ONLY,
            accessToOwnerOnly
        );
    }

    @Override
    public void updateMediaOwnerUserIdIfExists(
        long mediaId,
        long ownerUserId
    ) {
        Media entity = mediaRepository.findById(mediaId);
        if (entity != null) {
            entity.setOwnerUserId(ownerUserId);
            modelToEntityConverter.mergeUpdatedAtToEntity(entity);
            mediaRepository.save(entity);
        }
    }

    @Override
    public MediaModel updateMediaStatus(
        long mediaId,
        String status
    ) {
        Media entity = getMediaEntityByIdOrThrow(mediaId);
        entity.setStatus(status);
        modelToEntityConverter.mergeUpdatedAtToEntity(entity);
        mediaRepository.save(entity);
        return entityToModelConverter.toModel(entity);
    }

    @Override
    public MediaModel updateMediaPublicIfExists(
        long mediaId,
        boolean isPublic
    ) {
        Media entity = mediaRepository.findById(mediaId);
        if (entity != null) {
            entity.setPublicMedia(isPublic);
            modelToEntityConverter.mergeUpdatedAtToEntity(entity);
            mediaRepository.save(entity);
        }
        return entityToModelConverter.toModel(entity);
    }

    @Override
    public void updateMediasPublicIfExists(
        Collection<Long> mediaIds,
        boolean isPublic
    ) {
        if (mediaIds == null) {
            return;
        }
        mediaIds
            .parallelStream()
            .forEach(it ->
                updateMediaPublicIfExists(
                    it,
                    isPublic
                )
            );
    }

    @Override
    public MediaModel removeMedia(long mediaId) {
        Media entity = getMediaEntityByIdOrThrow(mediaId);
        removeMediaEntity(entity);
        return entityToModelConverter.toModel(entity);
    }

    @Override
    public MediaModel removeMedia(
        long byAdminId,
        long byUserId,
        String mediaName
    ) {
        Media entity = getMediaEntityByNameOrThrow(
            byAdminId,
            byUserId,
            mediaName
        );
        removeMediaEntity(entity);
        return entityToModelConverter.toModel(entity);
    }

    private void removeMediaEntity(Media entity) {
        String currentStatus = entity.getStatus();
        if (MediaStatus.REMOVED.equalsValue(currentStatus)) {
            entity.setStatus(DELETED);
        } else {
            entity.setStatus(MediaStatus.REMOVED.toString());
            modelToEntityConverter.mergeUpdatedAtToEntity(entity);
            mediaRepository.save(entity);
        }
    }

    @Override
    public void removeMediaPermanently(long mediaId) {
        mediaRepository.delete(mediaId);
    }

    @Override
    public boolean containsMedia(long mediaId) {
        return mediaRepository.containsById(mediaId);
    }

    @Override
    public boolean containsMedia(String mediaName) {
        return mediaRepository
            .findIdByNameOrOriginalName(mediaName) != null;
    }

    @Override
    public List<String> getAllMediaTypes() {
        return mediaRepository
            .findAllMediaTypes()
            .stream()
            .map(TypeResult::getType)
            .filter(EzyStrings::isNotBlank)
            .collect(Collectors.toList());
    }

    @Override
    public List<String> getAllMediaStatuses() {
        return mediaRepository
            .findAllMediaStatuses()
            .stream()
            .map(StatusResult::getStatus)
            .filter(EzyStrings::isNotBlank)
            .collect(Collectors.toList());
    }

    @Override
    public MediaModel getMediaById(long mediaId) {
        return entityToModelConverter.toModel(
            mediaRepository.findById(mediaId)
        );
    }

    @Override
    public MediaNameModel getMediaNameById(long mediaId) {
        return resultToModelConverter.toModel(
            mediaRepository.findMediaNameById(mediaId)
        );
    }

    @Override
    public List<MediaNameModel> getMediaNameListByIds(
        Collection<Long> mediaIds
    ) {
        if (mediaIds.isEmpty()) {
            return Collections.emptyList();
        }
        Map<Long, MediaNameModel> mediaMap = getMediaNameMapByIds(mediaIds);
        return mediaIds.stream()
            .map(mediaMap::get)
            .filter(Objects::nonNull)
            .collect(Collectors.toList());
    }

    @Override
    public Map<Long, MediaNameModel> getMediaNameMapByIds(
        Collection<Long> mediaIds
    ) {
        if (mediaIds.isEmpty()) {
            return Collections.emptyMap();
        }
        return mediaRepository.findMediaNamesByIds(mediaIds)
            .stream()
            .collect(
                Collectors.toMap(
                    MediaNameResult::getId,
                    resultToModelConverter::toModel,
                    (o, n) -> n
                )
            );
    }

    @Override
    public Map<Long, MediaTitleModel> getMediaTitleMapByIds(
        Collection<Long> mediaIds
    ) {
        if (mediaIds.isEmpty()) {
            return Collections.emptyMap();
        }
        return mediaRepository.findMediaTitlesByIds(mediaIds)
            .stream()
            .collect(
                Collectors.toMap(
                    MediaTitleResult::getId,
                    resultToModelConverter::toModel,
                    (o, n) -> n
                )
            );
    }

    @Override
    public MediaModel getMediaByName(
        long byAdminId,
        long byUserId,
        String mediaName
    ) {
        return entityToModelConverter.toModel(
            getMediaEntityByName(
                byAdminId,
                byUserId,
                mediaName
            )
        );
    }

    @Override
    public long getMediaIdByNameOrOriginalName(
        String mediaName
    ) {
        IdResult result = mediaRepository
            .findIdByNameOrOriginalName(mediaName);
        return result != null ? result.getId() : ZERO_LONG;
    }

    @Override
    public long getMediaIdByNameOrOriginalNameAndOwnerAdminId(
        String mediaName,
        long ownerAdminId
    ) {
        IdResult result = mediaRepository
            .findIdByNameOrOriginalNameAndOwnerAdminIdOrderByIdAsc(
                mediaName,
                ownerAdminId
            );
        return result != null ? result.getId() : ZERO_LONG;
    }

    @Override
    public long getMediaIdByNameOrOriginalNameAndOwnerUserId(
        String mediaName,
        long ownerUserId
    ) {
        IdResult result = mediaRepository
            .findIdByNameOrOriginalNameAndOwnerUserIdOrderByIdAsc(
                mediaName,
                ownerUserId
            );
        return result != null ? result.getId() : ZERO_LONG;
    }

    @Override
    public Map<Long, MediaModel> getMediaMapByIds(
        Collection<Long> mediaIds
    ) {
        if (mediaIds.isEmpty()) {
            return Collections.emptyMap();
        }
        return mediaRepository.findListByIds(mediaIds)
            .stream()
            .collect(
                Collectors.toMap(
                    Media::getId,
                    entityToModelConverter::toModel,
                    (o, n) -> n
                )
            );
    }

    @Override
    public long getMediaFileLength(
        MediaType mediaType,
        String mediaName
    ) {
        long fileLength = getMediaFileLengthOrNegative(
            mediaType,
            mediaName
        );
        if (fileLength >= ZERO_LONG) {
            return fileLength;
        }
        throw new ResourceNotFoundException("media");
    }

    @Override
    public long getMediaFileLengthOrNegative(
        MediaType mediaType,
        String mediaName
    ) {
        File mediaFile = fileSystemManager.getMediaFilePath(
            mediaType.getFolder(),
            mediaName
        );
        if (mediaFile.exists()) {
            return mediaFile.length();
        }
        return -1L;
    }

    @Override
    public long getMediaFileLengthOrZero(File mediaFile) {
        if (mediaFile.exists()) {
            return mediaFile.length();
        }
        return ZERO_LONG;
    }


    @Override
    public ImageSize getMediaImageSize(
        String imageName,
        MediaType mediaType
    ) {
        ImageSize imageSize = getMediaImageSizeOrNull(
            imageName,
            mediaType
        );
        if (imageSize != null) {
            return imageSize;
        }
        throw new ResourceNotFoundException("media");
    }

    @Override
    public ImageSize getMediaImageSize(
        long mediaId
    ) {
        Media media = mediaRepository.findById(mediaId);
        if (media == null) {
            throw new ResourceNotFoundException("media");
        }
        return getMediaImageSize(
            media.getName(),
            MediaType.ofName(media.getType())
        );
    }

    @Override
    public ImageSize getMediaImageSizeOrNull(
        String imageName,
        MediaType mediaType
    ) {
        File mediaFile = fileSystemManager.getMediaFilePath(
            mediaType.getFolder(),
            imageName
        );
        if (mediaFile.exists()) {
            return ImageProxy.getImageSize(mediaFile);
        }
        return null;
    }

    @Override
    public ImageSize getMediaImageSizeOrDefault(
        File mediaFile
    ) {
        if (mediaFile.exists()) {
            return ImageProxy.getImageSize(mediaFile);
        }
        return ImageSize.ZERO;
    }

    @Override
    public BigDecimal getMediaDurationInMinutes(long mediaId) {
        return uniqueDataService.getUniqueDataValueByDataTypeAndDataIdAndUniqueKey(
            TABLE_NAME_MEDIA,
            mediaId,
            META_KEY_DURATION_IN_MINUTES,
            UniqueDataModel::getDecimalValue,
            BigDecimal.ZERO
        );
    }

    @Override
    public Map<Long, BigDecimal> getMediaDurationInMinutesByIds(
        Collection<Long> mediaIds
    ) {
        return uniqueDataService.getUniqueDataValueMapByDataTypeAndDataIdsAndUniqueKey(
            TABLE_NAME_MEDIA,
            mediaIds,
            META_KEY_DURATION_IN_MINUTES,
            UniqueDataModel::getDecimalValue
        );
    }

    @Override
    public long getOwnerAdminIdByMediaId(long mediaId) {
        IdResult result = mediaRepository
            .findOwnerAdminIdById(mediaId);
        return result != null ? result.getId() : ZERO_LONG;
    }

    @Override
    public long getOwnerAdminIdByMediaName(String mediaName) {
        IdResult result = mediaRepository
            .findOwnerAdminIdByNameOrOriginalName(mediaName);
        return result != null ? result.getId() : ZERO_LONG;
    }

    @Override
    public long getOwnerUserIdByMediaId(long mediaId) {
        IdResult result = mediaRepository
            .findOwnerUserIdById(mediaId);
        return result != null ? result.getId() : ZERO_LONG;
    }

    @Override
    public long getOwnerUserIdByMediaName(String mediaName) {
        IdResult result = mediaRepository
            .findOwnerUserIdByNameOrOriginalName(mediaName);
        return result != null ? result.getId() : ZERO_LONG;
    }

    @Override
    public String getOriginalSizeFileNameByMediaId(
        long mediaId
    ) {
        return dataMetaService.getLatestMetaValueByDataIdAndMetaKey(
            TABLE_NAME_MEDIA,
            mediaId,
            META_KEY_ORIGINAL_SIZE_FILE_NAME
        );
    }

    @Override
    public Map<Long, String> getOriginalSizeFileNameMapByMediaIds(
        Collection<Long> mediaIds
    ) {
        if (mediaIds.isEmpty()) {
            return Collections.emptyMap();
        }
        return dataMetaService.getDataMetaValueMapByDataIds(
            TABLE_NAME_MEDIA,
            mediaIds,
            META_KEY_ORIGINAL_SIZE_FILE_NAME
        );
    }

    @Override
    public long getUpdatedAtByMediaName(String mediaName) {
        UpdatedAtValueResult result = mediaRepository
            .findUpdatedAtByNameOrOriginalName(mediaName);
        return entityToModelConverter.toTimestamp(
            updatedAtOrNull(result)
        );
    }

    @Override
    public boolean isPaymentRequiredByMediaId(
        long mediaId
    ) {
        return Boolean.parseBoolean(
            dataMetaService.getLatestMetaValueByDataIdAndMetaKey(
                TABLE_NAME_MEDIA,
                mediaId,
                META_KEY_PAYMENT_REQUIRED
            )
        );
    }

    @Override
    public boolean isAccessToOwnerOnlyByMediaId(
        long mediaId
    ) {
        return Boolean.parseBoolean(
            dataMetaService.getLatestMetaValueByDataIdAndMetaKey(
                TABLE_NAME_MEDIA,
                mediaId,
                META_KEY_ACCESS_TO_OWNER_ONLY
            )
        );
    }

    @Override
    public Set<Long> getAccessToOwnerOnlyMediaIds(
        Collection<Long> mediaIds
    ) {
        if (mediaIds.isEmpty()) {
            return Collections.emptySet();
        }
        return dataMetaService.getDataMetaValueMapByDataIds(
                TABLE_NAME_MEDIA,
                mediaIds,
                META_KEY_ACCESS_TO_OWNER_ONLY
            )
            .entrySet()
            .stream()
            .filter(it ->
                Boolean.parseBoolean(it.getValue())
            )
            .map(Map.Entry::getKey)
            .collect(Collectors.toSet());
    }

    protected Media getMediaEntityByIdOrThrow(
        long mediaId
    ) {
        Media entity = mediaRepository.findById(mediaId);
        if (entity == null) {
            throw new MediaNotFoundException(mediaId);
        }
        return entity;
    }

    protected Media getMediaEntityByName(
        long byAdminId,
        long byUserId,
        String mediaName
    ) {
        Media entity = mediaRepository.findByName(mediaName);
        if (entity == null) {
            entity = mediaRepository.findBySlug(mediaName);
        }
        if (entity == null && byAdminId > ZERO_LONG) {
            entity = mediaRepository
                .findByOriginalNameAndOwnerAdminIdOrderByIdAsc(
                    mediaName,
                    byAdminId
                );
        }
        if (entity == null && byUserId > ZERO_LONG) {
            entity = mediaRepository
                .findByOriginalNameAndOwnerUserIdOrderByIdAsc(
                    mediaName,
                    byUserId
                );
        }
        if (entity == null) {
            entity = mediaRepository
                .findByOriginalNameOrderByIdAsc(mediaName);
        }
        return entity;
    }

    protected Media getMediaEntityByNameOrThrow(
        long byAdminId,
        long byUserId,
        String mediaName
    ) {
        Media entity = getMediaEntityByName(
            byAdminId,
            byUserId,
            mediaName
        );
        if (entity == null) {
            throw new MediaNotFoundException(mediaName);
        }
        return entity;
    }
}
