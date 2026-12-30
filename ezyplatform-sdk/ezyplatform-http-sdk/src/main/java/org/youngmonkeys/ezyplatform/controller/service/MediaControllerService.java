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

package org.youngmonkeys.ezyplatform.controller.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tvd12.ezyfox.bean.EzySingletonFactory;
import com.tvd12.ezyfox.concurrent.EzyLazyInitializer;
import com.tvd12.ezyfox.stream.EzyInputStreamLoader;
import com.tvd12.ezyfox.util.EzyLoggable;
import com.tvd12.ezyfox.util.EzyReturner;
import com.tvd12.ezyhttp.client.HttpClient;
import com.tvd12.ezyhttp.client.data.DownloadFileResult;
import com.tvd12.ezyhttp.core.exception.HttpBadRequestException;
import com.tvd12.ezyhttp.core.exception.HttpNotAcceptableException;
import com.tvd12.ezyhttp.core.resources.ResourceDownloadManager;
import com.tvd12.ezyhttp.server.core.handler.ResourceRequestHandler;
import com.tvd12.ezyhttp.server.core.request.RequestArguments;
import com.tvd12.ezyhttp.server.core.resources.FileUploader;
import org.apache.tika.config.TikaConfig;
import org.apache.tika.io.TikaInputStream;
import org.apache.tika.metadata.Metadata;
import org.youngmonkeys.ezyplatform.converter.HttpModelToResponseConverter;
import org.youngmonkeys.ezyplatform.converter.HttpRequestToModelConverter;
import org.youngmonkeys.ezyplatform.data.FileMetadata;
import org.youngmonkeys.ezyplatform.data.ImageSize;
import org.youngmonkeys.ezyplatform.data.MediaFileSizeReductionResult;
import org.youngmonkeys.ezyplatform.entity.MediaType;
import org.youngmonkeys.ezyplatform.entity.UploadAction;
import org.youngmonkeys.ezyplatform.entity.UploadFrom;
import org.youngmonkeys.ezyplatform.event.CheckMediaAccessEvent;
import org.youngmonkeys.ezyplatform.event.EventHandlerManager;
import org.youngmonkeys.ezyplatform.event.GetMediaDetailsEvent;
import org.youngmonkeys.ezyplatform.event.GetMediaFilePathEvent;
import org.youngmonkeys.ezyplatform.event.MediaAddedEvent;
import org.youngmonkeys.ezyplatform.event.MediaDownloadEvent;
import org.youngmonkeys.ezyplatform.event.MediaFileSizeReducedEvent;
import org.youngmonkeys.ezyplatform.event.MediaFileSizeReductionEvent;
import org.youngmonkeys.ezyplatform.event.MediaRemovedEvent;
import org.youngmonkeys.ezyplatform.event.MediaReplacedEvent;
import org.youngmonkeys.ezyplatform.event.MediaUpdatedEvent;
import org.youngmonkeys.ezyplatform.event.MediaUploadEvent;
import org.youngmonkeys.ezyplatform.event.MediaUploadedEvent;
import org.youngmonkeys.ezyplatform.event.ValidateMediaOwnerEvent;
import org.youngmonkeys.ezyplatform.exception.MediaNotFoundException;
import org.youngmonkeys.ezyplatform.exception.ResourceNotFoundException;
import org.youngmonkeys.ezyplatform.io.FolderProxy;
import org.youngmonkeys.ezyplatform.manager.FileSystemManager;
import org.youngmonkeys.ezyplatform.media.MediaDeleteArguments;
import org.youngmonkeys.ezyplatform.media.MediaDownloadArguments;
import org.youngmonkeys.ezyplatform.media.MediaFileSizeReductionArguments;
import org.youngmonkeys.ezyplatform.media.MediaTypeResolver;
import org.youngmonkeys.ezyplatform.media.MediaUpDownloader;
import org.youngmonkeys.ezyplatform.media.MediaUpDownloaderManager;
import org.youngmonkeys.ezyplatform.media.MediaUploadArguments;
import org.youngmonkeys.ezyplatform.media.MediaUploadFromUrlArguments;
import org.youngmonkeys.ezyplatform.model.AddMediaModel;
import org.youngmonkeys.ezyplatform.model.DataMetaModel;
import org.youngmonkeys.ezyplatform.model.MediaDetailsModel;
import org.youngmonkeys.ezyplatform.model.MediaModel;
import org.youngmonkeys.ezyplatform.model.PaginationModel;
import org.youngmonkeys.ezyplatform.model.ReplaceMediaModel;
import org.youngmonkeys.ezyplatform.model.SaveMediaFileFromUrlModel;
import org.youngmonkeys.ezyplatform.model.UpdateMediaModel;
import org.youngmonkeys.ezyplatform.pagination.DataMetaPaginationParameterConverter;
import org.youngmonkeys.ezyplatform.pagination.DefaultDataMetaFilter;
import org.youngmonkeys.ezyplatform.pagination.MediaFilter;
import org.youngmonkeys.ezyplatform.pagination.MediaPaginationParameterConverter;
import org.youngmonkeys.ezyplatform.request.AddMediaFromUrlRequest;
import org.youngmonkeys.ezyplatform.request.UpdateMediaIncludeUrlRequest;
import org.youngmonkeys.ezyplatform.request.UpdateMediaRequest;
import org.youngmonkeys.ezyplatform.response.MediaResponse;
import org.youngmonkeys.ezyplatform.response.ReplacedMediaFileResponse;
import org.youngmonkeys.ezyplatform.service.MediaFileService;
import org.youngmonkeys.ezyplatform.service.MediaService;
import org.youngmonkeys.ezyplatform.service.PaginationDataMetaService;
import org.youngmonkeys.ezyplatform.service.PaginationMediaService;
import org.youngmonkeys.ezyplatform.service.SettingService;
import org.youngmonkeys.ezyplatform.util.HttpRequests;
import org.youngmonkeys.ezyplatform.util.Uris;
import org.youngmonkeys.ezyplatform.validator.CommonValidator;
import org.youngmonkeys.ezyplatform.validator.MediaValidator;

import javax.servlet.AsyncContext;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.Part;
import java.io.File;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.LongSupplier;
import java.util.function.Predicate;
import java.util.stream.Collectors;

import static com.tvd12.ezyfox.io.EzyStrings.isBlank;
import static com.tvd12.ezyfox.io.EzyStrings.isNotBlank;
import static java.util.Collections.singletonMap;
import static org.youngmonkeys.ezyplatform.constant.CommonConstants.DELETED;
import static org.youngmonkeys.ezyplatform.constant.CommonConstants.MEDIA_FILE_TIME_FORMATTER;
import static org.youngmonkeys.ezyplatform.constant.CommonConstants.META_KEY_REPLACED_FILE_NAME;
import static org.youngmonkeys.ezyplatform.constant.CommonConstants.NULL_STRING;
import static org.youngmonkeys.ezyplatform.constant.CommonConstants.PREFIX_REPLACED_MEDIA_FILE;
import static org.youngmonkeys.ezyplatform.constant.CommonConstants.ZERO;
import static org.youngmonkeys.ezyplatform.constant.CommonConstants.ZERO_LONG;
import static org.youngmonkeys.ezyplatform.constant.CommonTableNames.TABLE_NAME_MEDIA;
import static org.youngmonkeys.ezyplatform.model.MediaDetailsModel.fromMediaModel;
import static org.youngmonkeys.ezyplatform.pagination.PaginationModelFetchers.getPaginationModelBySortOrder;
import static org.youngmonkeys.ezyplatform.util.MediaTypes.getMediaFolder;
import static org.youngmonkeys.ezyplatform.util.MediaTypes.isCustomMediaType;
import static org.youngmonkeys.ezyplatform.validator.DefaultValidator.isValidExternalUrl;

@SuppressWarnings("MethodCount")
public class MediaControllerService extends EzyLoggable {

    private final HttpClient httpClient;
    private final EventHandlerManager eventHandlerManager;
    private final FileSystemManager fileSystemManager;
    private final EzyInputStreamLoader inputStreamLoader;
    private final MediaUpDownloaderManager mediaUpDownloaderManager;
    private final ObjectMapper objectMapper;
    private final ResourceDownloadManager resourceDownloadManager;
    private final MediaService mediaService;
    private final MediaFileService mediaFileService;
    private final PaginationMediaService paginationMediaService;
    private final SettingService settingService;
    private final CommonValidator commonValidator;
    private final MediaValidator mediaValidator;
    private final MediaPaginationParameterConverter mediaPaginationParameterConverter;
    private final HttpModelToResponseConverter modelToResponseConverter;
    private final HttpRequestToModelConverter requestToModelConverter;
    private final EzyLazyInitializer<FileUploader> fileUploaderWrapper;
    private final EzyLazyInitializer<List<MediaTypeResolver>> mediaTypeResolversWrapper;
    private final PaginationDataMetaService paginationDataMetaService;
    private final DataMetaPaginationParameterConverter dataMetaPaginationParameterConverter;

    private final EzyLazyInitializer<TikaConfig> tika =
        new EzyLazyInitializer<>(() ->
            EzyReturner.returnWithException(TikaConfig::new)
        );

    private static final AtomicLong DUPLICATED_MEDIA_COUNT = new AtomicLong();

    public MediaControllerService(
        HttpClient httpClient,
        EventHandlerManager eventHandlerManager,
        FileSystemManager fileSystemManager,
        EzyInputStreamLoader inputStreamLoader,
        MediaUpDownloaderManager mediaUpDownloaderManager,
        ObjectMapper objectMapper,
        ResourceDownloadManager resourceDownloadManager,
        EzySingletonFactory singletonFactory,
        MediaService mediaService,
        MediaFileService mediaFileService,
        PaginationDataMetaService paginationDataMetaService,
        PaginationMediaService paginationMediaService,
        SettingService settingService,
        CommonValidator commonValidator,
        MediaValidator mediaValidator,
        DataMetaPaginationParameterConverter dataMetaPaginationParameterConverter,
        MediaPaginationParameterConverter mediaPaginationParameterConverter,
        HttpModelToResponseConverter modelToResponseConverter,
        HttpRequestToModelConverter requestToModelConverter
    ) {
        this.httpClient = httpClient;
        this.mediaService = mediaService;
        this.mediaFileService = mediaFileService;
        this.paginationDataMetaService = paginationDataMetaService;
        this.paginationMediaService = paginationMediaService;
        this.settingService = settingService;
        this.objectMapper = objectMapper;
        this.inputStreamLoader = inputStreamLoader;
        this.commonValidator = commonValidator;
        this.mediaValidator = mediaValidator;
        this.eventHandlerManager = eventHandlerManager;
        this.fileSystemManager = fileSystemManager;
        this.mediaUpDownloaderManager = mediaUpDownloaderManager;
        this.resourceDownloadManager = resourceDownloadManager;
        this.dataMetaPaginationParameterConverter = dataMetaPaginationParameterConverter;
        this.mediaPaginationParameterConverter = mediaPaginationParameterConverter;
        this.modelToResponseConverter = modelToResponseConverter;
        this.requestToModelConverter = requestToModelConverter;
        this.fileUploaderWrapper = new EzyLazyInitializer<>(
            () -> singletonFactory.getSingletonCast(
                FileUploader.class
            )
        );
        this.mediaTypeResolversWrapper = new EzyLazyInitializer<>(
            () -> {
                @SuppressWarnings("unchecked")
                List<MediaTypeResolver> resolvers = singletonFactory
                    .getSingletonsOf(MediaTypeResolver.class);
                return resolvers
                    .stream()
                    .sorted(
                        Comparator.comparingInt(
                            MediaTypeResolver::getPriority
                        ).reversed()
                    )
                    .collect(Collectors.toList());
            }
        );
    }

    public FileMetadata resolveMediaType(
        String uploadFrom,
        FileMetadata fileMetadata,
        boolean avatar
    ) {
        if (avatar) {
            return fileMetadata;
        }
        for (MediaTypeResolver resolver : mediaTypeResolversWrapper.get()) {
            String mediaType = resolver.resolveMediaType(
                uploadFrom,
                fileMetadata
            );
            if (isBlank(mediaType)) {
                continue;
            }
            if (isCustomMediaType(mediaType)) {
                return FileMetadata.builder()
                    .fileMetadata(fileMetadata)
                    .customMediaType(mediaType)
                    .build();
            }
            logger.warn(
                "media type resolver: {} returned invalid media type: {}",
                resolver.getClass().getName(),
                mediaType
            );
        }
        return fileMetadata;
    }

    public void addMedia(
        HttpServletRequest request,
        HttpServletResponse response,
        String uploadFrom,
        long ownerAdminId,
        long ownerUserId,
        boolean avatar,
        boolean notPublic
    ) throws Exception {
        addMedia(
            request,
            response,
            uploadFrom,
            ownerAdminId,
            ownerUserId,
            avatar,
            notPublic,
            settingService.getMaxUploadFileSize()
        );
    }

    @SuppressWarnings("MethodLength")
    public void addMedia(
        HttpServletRequest request,
        HttpServletResponse response,
        String uploadFrom,
        long ownerAdminId,
        long ownerUserId,
        boolean avatar,
        boolean notPublic,
        long maxFileSize
    ) throws Exception {
        String mediaUploaderName = settingService
            .getMediaUpDownloaderName();
        FileUploader fileUploader = fileUploaderWrapper.get();
        Part filePart = HttpRequests.getPart(request, "file");
        if (filePart == null) {
            Collection<Part> parts = request.getParts();
            if (!parts.isEmpty()) {
                filePart = parts.iterator().next();
            }
        }
        FileMetadata fileMetadata = resolveMediaType(
            uploadFrom,
            mediaValidator.validateFilePart(filePart, avatar),
            avatar
        );
        MediaUpDownloader mediaUpDownloader = mediaUpDownloaderManager
            .getMediaUpDownloaderByName(mediaUploaderName);
        boolean useMediaUpDownloader = mediaUpDownloader != null
            && mediaUpDownloader.isUploadSupported();
        if (!useMediaUpDownloader && fileUploader == null) {
            throw new HttpNotAcceptableException(
                singletonMap("fileUpload", "disabled")
            );
        }
        eventHandlerManager.handleEvent(
            MediaUploadEvent.builder()
                .byAdminId(ownerAdminId)
                .byUserId(ownerUserId)
                .uploadFrom(uploadFrom)
                .ownerAdminId(ownerAdminId)
                .ownerUserId(ownerUserId)
                .fileMetadata(fileMetadata)
                .build()
        );
        if (useMediaUpDownloader) {
            mediaUpDownloader.upload(
                MediaUploadArguments.builder()
                    .tika(tika.get())
                    .fileUploader(fileUploader)
                    .request(request)
                    .response(response)
                    .uploadFrom(uploadFrom)
                    .action(UploadAction.ADD)
                    .fileMetadata(fileMetadata)
                    .ownerAdminId(ownerAdminId)
                    .ownerUserId(ownerUserId)
                    .byAdminId(ownerAdminId)
                    .byUserId(ownerUserId)
                    .avatar(avatar)
                    .notPublic(notPublic)
                    .build()
            );
            return;
        }
        validateMaxDiskUsage(fileMetadata.getFileSize());
        String submittedFileName = fileMetadata.getSubmittedFileName();
        String fileExtension = fileMetadata.getExtension();
        String containerFolder = fileMetadata.getMediaFolder();
        String newFileName = mediaService.generateMediaFileName(
            submittedFileName,
            fileExtension
        );
        AsyncContext asyncContext = request.getAsyncContext();
        File mediaFilePath = fileSystemManager.getMediaFilePath(
            containerFolder,
            newFileName
        );
        fileUploader.accept(
            asyncContext,
            filePart,
            mediaFilePath,
            maxFileSize,
            () -> {
                MediaFileSizeReductionResult reduceResult =
                    reduceMediaFileSize(
                        ownerAdminId,
                        ownerUserId,
                        fileMetadata.getMediaType(),
                        mediaFilePath
                    );
                String storedFileName = reduceResult
                    .getNewFileNameOrDefault(newFileName);
                File storedMediaFilePath = isBlank(reduceResult.getNewFileName())
                    ? mediaFilePath
                    : new File(mediaFilePath.getParentFile(), storedFileName);
                String newOriginalFileName = generateNewMediaOriginalNameIfNeed(
                    submittedFileName
                );
                MediaModel model = mediaService.addMedia(
                    uploadFrom,
                    AddMediaModel.builder()
                        .ownerAdminId(ownerAdminId)
                        .ownerUserId(ownerUserId)
                        .fileName(storedFileName)
                        .originalFileName(newOriginalFileName)
                        .mediaType(fileMetadata.getMediaTypeText())
                        .mimeType(
                            reduceResult.getNewFileMimeTypeOrDefault(
                                fileMetadata.getMimeType()
                            )
                        )
                        .fileSize(
                            reduceResult.getNewFileSizeOrDefault(
                                storedMediaFilePath.length()
                            )
                        )
                        .notPublic(notPublic)
                        .build()
                );
                long mediaId = model.getId();
                saveMediaFileSizeReductionResult(
                    mediaId,
                    reduceResult,
                    NULL_STRING
                );
                saveMediaOriginalNameIfNeed(
                    mediaId,
                    submittedFileName,
                    newOriginalFileName
                );
                eventHandlerManager.handleEvent(
                    MediaUploadedEvent.builder()
                        .byAdminId(ownerAdminId)
                        .byUserId(ownerUserId)
                        .media(model)
                        .mediaFilePath(storedMediaFilePath)
                        .build()
                );
                byte[] responseBytes = objectMapper
                    .writeValueAsString(model)
                    .getBytes();
                response.getOutputStream().write(responseBytes);
            }
        );
    }

    public MediaModel addMedia(
        String uploadFrom,
        long ownerAdminId,
        long ownerUserId,
        AddMediaFromUrlRequest request,
        boolean notPublic
    ) {
        mediaValidator.validate(request);
        eventHandlerManager.handleEvent(
            MediaUploadEvent.builder()
                .byAdminId(ownerAdminId)
                .byUserId(ownerUserId)
                .uploadFrom(uploadFrom)
                .ownerAdminId(ownerAdminId)
                .ownerUserId(ownerUserId)
                .fileMetadata(
                    FileMetadata.builder()
                        .extension(
                            Uris.getFileExtensionInUrl(request.getUrl())
                        )
                        .mediaType(request.getType())
                        .fileSize(request.getFileSize())
                        .build()
                )
                .mediaUrl(request.getUrl())
                .build()
        );
        String mediaName = mediaService.generateMediaFileName(
            request.getUrl(),
            request.getType().toString().toLowerCase(Locale.ROOT)
        );
        String originalName = request.getOriginalName();
        String newOriginalFileName = generateNewMediaOriginalNameIfNeed(
            originalName
        );
        request.setOriginalName(newOriginalFileName);
        AddMediaModel model = requestToModelConverter.toModel(
            ownerAdminId,
            ownerUserId,
            mediaName,
            request,
            notPublic
        );
        MediaModel media = mediaService.addMedia(uploadFrom, model);
        saveMediaOriginalNameIfNeed(
            media.getId(),
            originalName,
            newOriginalFileName
        );
        eventHandlerManager.handleEvent(
            MediaAddedEvent.builder()
                .byAdminId(ownerAdminId)
                .byUserId(ownerUserId)
                .media(media)
                .build()
        );
        return media;
    }

    public void validateMaxDiskUsage(long additionalSize) {
        int maxDiskUsagePercentage = settingService.getMaxDiskUsagePercentage();
        if (maxDiskUsagePercentage <= ZERO) {
            return;
        }
        double diskUsedPercentage = fileSystemManager
            .getDiskUsedPercentage(additionalSize);
        if (diskUsedPercentage > maxDiskUsagePercentage) {
            throw new HttpBadRequestException(
                singletonMap("diskUsage", "exceeded")
            );
        }
    }

    public void replaceMedia(
        HttpServletRequest request,
        HttpServletResponse response,
        long byAdminId,
        long byUserId,
        long mediaId,
        Predicate<MediaModel> validMediaCondition
    ) throws Exception {
        replaceMedia(
            request,
            response,
            byAdminId,
            byUserId,
            mediaService.getMediaById(mediaId),
            validMediaCondition
        );
    }

    public void replaceMedia(
        HttpServletRequest request,
        HttpServletResponse response,
        long byAdminId,
        long byUserId,
        String mediaName,
        Predicate<MediaModel> validMediaCondition
    ) throws Exception {
        replaceMedia(
            request,
            response,
            byAdminId,
            byUserId,
            mediaService.getMediaByName(
                byAdminId,
                byUserId,
                mediaName
            ),
            validMediaCondition
        );
    }

    public void replaceMedia(
        HttpServletRequest request,
        HttpServletResponse response,
        long byAdminId,
        long byUserId,
        MediaModel media,
        Predicate<MediaModel> validMediaCondition
    ) throws Exception {
        replaceMedia(
            request,
            response,
            byAdminId,
            byUserId,
            media,
            validMediaCondition,
            settingService::getMaxUploadFileSize
        );
    }

    public void replaceMedia(
        HttpServletRequest request,
        HttpServletResponse response,
        long byAdminId,
        long byUserId,
        MediaModel media,
        Predicate<MediaModel> validMediaCondition,
        long maxFileSize
    ) throws Exception {
        replaceMedia(
            request,
            response,
            byAdminId,
            byUserId,
            media,
            validMediaCondition,
            () -> maxFileSize
        );
    }

    @SuppressWarnings("MethodLength")
    private void replaceMedia(
        HttpServletRequest request,
        HttpServletResponse response,
        long byAdminId,
        long byUserId,
        MediaModel media,
        Predicate<MediaModel> validMediaCondition,
        LongSupplier maxFileSizeSupplier
    ) throws Exception {
        if (!isManageableMedia(media, validMediaCondition)) {
            throw new ResourceNotFoundException("media");
        }
        long mediaId = media.getId();
        String mediaUploaderName = settingService
            .getMediaUpDownloaderName();
        FileUploader fileUploader = fileUploaderWrapper.get();
        String uploadFrom = media.getUploadFrom();
        Part filePart = HttpRequests.getPart(request, "file");
        if (filePart == null) {
            Collection<Part> parts = request.getParts();
            if (!parts.isEmpty()) {
                filePart = parts.iterator().next();
            }
        }
        boolean avatar = media.getType() == MediaType.AVATAR;
        FileMetadata fileMetadata = resolveMediaType(
            uploadFrom,
            mediaValidator.validateFilePart(filePart, avatar),
            avatar
        );
        MediaUpDownloader mediaUpDownloader = mediaUpDownloaderManager
            .getMediaUpDownloaderByName(mediaUploaderName);
        boolean useMediaUpDownloader = mediaUpDownloader != null
            && mediaUpDownloader.isUploadSupported();
        if (!useMediaUpDownloader && fileUploader == null) {
            throw new HttpNotAcceptableException(
                singletonMap("fileUpload", "disabled")
            );
        }
        long ownerAdminId = media.getOwnerAdminId();
        long ownerUserId = media.getOwnerUserId();
        eventHandlerManager.handleEvent(
            MediaUploadEvent.builder()
                .byAdminId(byAdminId)
                .byUserId(byUserId)
                .uploadFrom(uploadFrom)
                .ownerAdminId(ownerAdminId)
                .ownerUserId(ownerUserId)
                .media(media)
                .fileMetadata(fileMetadata)
                .build()
        );
        if (useMediaUpDownloader) {
            mediaUpDownloader.upload(
                MediaUploadArguments.builder()
                    .tika(tika.get())
                    .fileUploader(fileUploader)
                    .request(request)
                    .response(response)
                    .uploadFrom(uploadFrom)
                    .action(UploadAction.REPLACE)
                    .fileMetadata(fileMetadata)
                    .mediaId(mediaId)
                    .ownerAdminId(ownerAdminId)
                    .ownerUserId(ownerUserId)
                    .byAdminId(byAdminId)
                    .byUserId(byUserId)
                    .avatar(avatar)
                    .notPublic(!media.isPublicMedia())
                    .build()
            );
            return;
        }
        String containerFolder = fileMetadata.getMediaFolder();
        String fileName = media.getName();
        AsyncContext asyncContext = request.getAsyncContext();
        File mediaFilePath = fileSystemManager.getMediaFilePath(
            containerFolder,
            fileName
        );
        boolean keepReplacedMediaFile = settingService.isAllowKeepingReplacedMedia()
            && mediaFilePath.exists();
        validateMaxDiskUsage(
            fileMetadata.getFileSize()
                + (keepReplacedMediaFile ? mediaFilePath.length() : ZERO_LONG)
        );
        if (keepReplacedMediaFile) {
            String replacedFileName = PREFIX_REPLACED_MEDIA_FILE
                + MEDIA_FILE_TIME_FORMATTER.format(
                    LocalDateTime.now(ZoneOffset.UTC)
                )
                + "_"
                + fileName;
            FolderProxy.copyFile(
                mediaFilePath,
                new File(mediaFilePath.getParentFile(), replacedFileName)
            );
            mediaService.saveMediaReplacedFileNameIfNotExists(
                mediaId,
                replacedFileName
            );
            mediaService.saveMediaSlugIfNotExists(
                mediaId,
                replacedFileName
            );
        }
        fileUploader.accept(
            asyncContext,
            filePart,
            mediaFilePath,
            maxFileSizeSupplier.getAsLong(),
            () -> {
                MediaFileSizeReductionResult reduceResult = reduceMediaFileSize(
                    ownerAdminId,
                    ownerUserId,
                    media,
                    fileMetadata.getMediaType(),
                    mediaFilePath,
                    ZERO_LONG
                );
                String storedFileName = reduceResult
                    .getNewFileNameOrDefault(fileName);
                File storedMediaFilePath = isBlank(reduceResult.getNewFileName())
                    ? mediaFilePath
                    : new File(mediaFilePath.getParentFile(), storedFileName);
                MediaModel model = mediaService.replaceMedia(
                    ReplaceMediaModel.builder()
                        .mediaId(mediaId)
                        .fileName(storedFileName)
                        .mediaType(fileMetadata.getMediaTypeText())
                        .mimeType(
                            reduceResult.getNewFileMimeTypeOrDefault(
                                fileMetadata.getMimeType()
                            )
                        )
                        .fileSize(
                            reduceResult.getNewFileSizeOrDefault(
                                storedMediaFilePath.length()
                            )
                        )
                        .build()
                );
                saveMediaFileSizeReductionResult(
                    mediaId,
                    reduceResult,
                    fileName
                );
                eventHandlerManager.handleEvent(
                    MediaReplacedEvent.builder()
                        .byAdminId(byAdminId)
                        .byUserId(byUserId)
                        .media(model)
                        .mediaFilePath(storedMediaFilePath)
                        .build()
                );
                byte[] responseBytes = objectMapper
                    .writeValueAsString(model)
                    .getBytes();
                response.getOutputStream().write(responseBytes);
            }
        );
    }

    public long saveMediaFile(
        MediaType mediaType,
        String mediaUrl,
        UploadFrom uploadFrom,
        long ownerAdminId,
        long ownerUserId
    ) {
        return saveMediaFileFromUrl(
            uploadFrom.toString(),
            ownerAdminId,
            ownerUserId,
            SaveMediaFileFromUrlModel.builder()
                .mediaType(mediaType.toString())
                .mediaUrl(mediaUrl)
                .build()
        );
    }

    /**
     * Saves a media file from the URL in the given model.
     *
     * <p>When an error occurs, this method catches the exception, writes a
     * warning log with the media URL and exception details, and returns {@code 0}.
     * The generated log can contain sensitive information if the URL or exception
     * message includes credentials, tokens, private paths, or other confidential
     * data. Use {@link #saveMediaFileFromUrlOrThrow(String, long, long,
     * SaveMediaFileFromUrlModel)} when you need to handle the exception yourself
     * or avoid logging sensitive information from this method.</p>
     *
     * @return the saved media ID, or {@code 0} if the URL is blank or the media
     *     file cannot be saved.
     */
    @SuppressWarnings("MethodLength")
    public long saveMediaFileFromUrl(
        String uploadFrom,
        long ownerAdminId,
        long ownerUserId,
        SaveMediaFileFromUrlModel model
    ) {
        try {
            return saveMediaFileFromUrlOrThrow(
                uploadFrom,
                ownerAdminId,
                ownerUserId,
                model
            );
        } catch (Exception e) {
            logger.warn(
                "can not download media from url: {}",
                model.getMediaUrl(),
                e
            );
            return ZERO_LONG;
        }
    }

    @SuppressWarnings("MethodLength")
    public long saveMediaFileFromUrlOrThrow(
        String uploadFrom,
        long ownerAdminId,
        long ownerUserId,
        SaveMediaFileFromUrlModel model
    ) throws Exception {
        String mediaUrl = model.getMediaUrl();
        if (isBlank(mediaUrl)) {
            return ZERO_LONG;
        }
        if (!isValidExternalUrl(mediaUrl)) {
            throw new HttpBadRequestException(
                singletonMap("mediaUrl", "invalid")
            );
        }
        String mediaTypeText = model.getMediaType();
        boolean isNotPublic = model.isNotPublic();
        eventHandlerManager.handleEvent(
            MediaUploadEvent.builder()
                .byAdminId(ownerAdminId)
                .byUserId(ownerUserId)
                .uploadFrom(uploadFrom)
                .ownerAdminId(ownerAdminId)
                .ownerUserId(ownerUserId)
                .fileMetadata(
                    FileMetadata.builder()
                        .extension(Uris.getFileExtensionInUrl(mediaUrl))
                        .mediaType(MediaType.ofName(mediaTypeText))
                        .customMediaType(
                            isCustomMediaType(mediaTypeText)
                                ? mediaTypeText
                                : null
                        )
                        .build()
                )
                .mediaUrl(mediaUrl)
                .build()
        );
        String mediaUploaderName = settingService
            .getMediaUpDownloaderName();
        MediaUpDownloader mediaUpDownloader = mediaUpDownloaderManager
            .getMediaUpDownloaderByName(mediaUploaderName);
        if (mediaUpDownloader != null
            && mediaUpDownloader.isUploadFromUrlSupported()
        ) {
            return mediaUpDownloader.uploadFromUrl(
                MediaUploadFromUrlArguments.builder()
                    .tika(tika.get())
                    .httpClient(httpClient)
                    .uploadFrom(uploadFrom)
                    .action(UploadAction.ADD)
                    .mediaType(mediaTypeText)
                    .mediaUrl(mediaUrl)
                    .ownerAdminId(ownerAdminId)
                    .ownerUserId(ownerUserId)
                    .byAdminId(ownerAdminId)
                    .byUserId(ownerUserId)
                    .notPublic(isNotPublic)
                    .build()
            );
        }
        MediaType mediaType = MediaType.ofName(mediaTypeText);
        File outFolder = fileSystemManager.getMediaFolderPath(
            getMediaFolder(mediaTypeText)
        );
        String fileName = mediaService.generateMediaFileName(
            mediaUrl,
            Uris.getFileExtensionInUrl(mediaUrl)
        );
        validateMaxDiskUsage(ZERO_LONG);
        DownloadFileResult result = httpClient.download(
            mediaUrl,
            outFolder,
            fileName
        );
        String newFileName = result.getNewFileName();
        Path mediaFilePath = outFolder
            .toPath()
            .resolve(newFileName);
        try {
            validateMaxDiskUsage(ZERO_LONG);
        } catch (HttpBadRequestException e) {
            Files.deleteIfExists(mediaFilePath);
            throw e;
        }
        org.apache.tika.mime.MediaType tikaMediaType;
        try (
            InputStream inputStream = Files.newInputStream(
                mediaFilePath
            )
        ) {
            tikaMediaType = tika.get().getDetector().detect(
                TikaInputStream.get(inputStream),
                new Metadata()
            );
        }
        MediaFileSizeReductionResult reduceResult = reduceMediaFileSize(
            ownerAdminId,
            ownerUserId,
            mediaType,
            mediaFilePath.toFile()
        );
        String storedFileName = reduceResult
            .getNewFileNameOrDefault(newFileName);
        Path storedMediaFilePath = isBlank(reduceResult.getNewFileName())
            ? mediaFilePath
            : mediaFilePath.resolveSibling(storedFileName);
        String originalName = result.getOriginalFileName();
        String newOriginalFileName = generateNewMediaOriginalNameIfNeed(
            originalName
        );
        MediaModel media = mediaService.addMedia(
            uploadFrom,
            AddMediaModel.builder()
                .fileName(storedFileName)
                .originalFileName(newOriginalFileName)
                .mediaType(mediaTypeText)
                .mimeType(
                    reduceResult.getNewFileMimeTypeOrDefault(
                        tikaMediaType.toString()
                    )
                )
                .fileSize(
                    reduceResult.getNewFileSizeOrDefault(
                        Files.size(storedMediaFilePath)
                    )
                )
                .ownerAdminId(ownerAdminId)
                .ownerUserId(ownerUserId)
                .notPublic(isNotPublic)
                .build()
        );
        long mediaId = media.getId();
        saveMediaFileSizeReductionResult(
            mediaId,
            reduceResult,
            NULL_STRING
        );
        saveMediaOriginalNameIfNeed(
            mediaId,
            originalName,
            newOriginalFileName
        );
        eventHandlerManager.handleEvent(
            MediaUploadedEvent.builder()
                .byAdminId(ownerAdminId)
                .byUserId(ownerUserId)
                .media(media)
                .mediaFilePath(storedMediaFilePath.toFile())
                .build()
        );
        return media.getId();
    }

    public MediaFileSizeReductionResult reduceMediaFileSizeById(
        long byAdminId,
        long byUserId,
        long mediaId,
        long expectedFileSize,
        Predicate<MediaModel> validMediaCondition
    ) {
        MediaModel media = mediaService.getMediaById(mediaId);
        if (!isManageableMedia(media, validMediaCondition)) {
            throw new MediaNotFoundException(mediaId);
        }
        return reduceMediaFileSizeAnyway(
            byAdminId,
            byUserId,
            media,
            expectedFileSize
        );
    }

    public MediaFileSizeReductionResult reduceMediaFileSizeByName(
        long byAdminId,
        long byUserId,
        String mediaName,
        long expectedFileSize,
        Predicate<MediaModel> validMediaCondition
    ) {
        MediaModel media = mediaService.getMediaByName(
            byAdminId,
            byUserId,
            mediaName
        );
        if (!isManageableMedia(media, validMediaCondition)) {
            throw new MediaNotFoundException(mediaName);
        }
        return reduceMediaFileSizeAnyway(
            byAdminId,
            byUserId,
            media,
            expectedFileSize
        );
    }

    public MediaFileSizeReductionResult reduceMediaFileSizeAnyway(
        long byAdminId,
        long byUserId,
        MediaModel media,
        long expectedFileSize
    ) {
        String fileName = media.getName();
        MediaType mediaType = media.getType();
        String containerFolder = getMediaFolder(media.getTypeText());
        File mediaFilePath = fileSystemManager.getMediaFilePath(
            containerFolder,
            fileName
        );
        MediaFileSizeReductionResult reduceResult = reduceMediaFileSize(
            byAdminId,
            byUserId,
            media,
            mediaType,
            mediaFilePath,
            expectedFileSize
        );
        long mediaId = media.getId();
        String storedFileName = reduceResult
            .getNewFileNameOrDefault(fileName);
        File storedMediaFilePath = isBlank(reduceResult.getNewFileName())
            ? mediaFilePath
            : new File(mediaFilePath.getParentFile(), storedFileName);
        MediaModel model = mediaService.replaceMedia(
            ReplaceMediaModel.builder()
                .mediaId(mediaId)
                .fileName(storedFileName)
                .originalFileName(media.getOriginalName())
                .mediaType(media.getTypeText())
                .mimeType(
                    reduceResult.getNewFileMimeTypeOrDefault(
                        media.getMimeType()
                    )
                )
                .fileSize(
                    reduceResult.getNewFileSizeOrDefault(
                        storedMediaFilePath.exists()
                            ? storedMediaFilePath.length()
                            : media.getFileSize()
                    )
                )
                .build()
        );
        saveMediaFileSizeReductionResult(
            media.getId(),
            reduceResult,
            fileName
        );
        eventHandlerManager.handleEvent(
            MediaFileSizeReducedEvent.builder()
                .byAdminId(byAdminId)
                .byUserId(byUserId)
                .media(model)
                .mediaFilePath(storedMediaFilePath)
                .build()
        );
        return reduceResult;
    }

    public MediaFileSizeReductionResult reduceMediaFileSize(
        long byAdminId,
        long byUserId,
        MediaType mediaType,
        File mediaFilePath
    ) {
        return reduceMediaFileSize(
            byAdminId,
            byUserId,
            mediaType,
            mediaFilePath,
            ZERO_LONG
        );
    }

    public MediaFileSizeReductionResult reduceMediaFileSize(
        long byAdminId,
        long byUserId,
        MediaType mediaType,
        File mediaFilePath,
        long expectedFileSize
    ) {
        return reduceMediaFileSize(
            byAdminId,
            byUserId,
            null,
            mediaType,
            mediaFilePath,
            expectedFileSize
        );
    }

    public MediaFileSizeReductionResult reduceMediaFileSize(
        long byAdminId,
        long byUserId,
        MediaModel media,
        MediaType mediaType,
        File mediaFilePath,
        long expectedFileSize
    ) {
        if (!settingService.isAllowReduceMediaFileSize()) {
            return MediaFileSizeReductionResult.builder().build();
        }
        String mediaUploaderName = settingService
            .getMediaUpDownloaderName();
        MediaUpDownloader mediaUpDownloader = mediaUpDownloaderManager
            .getMediaUpDownloaderByName(mediaUploaderName);
        if (mediaUpDownloader != null
            && mediaUpDownloader.isReduceMediaSupported()
        ) {
            return mediaUpDownloader.reduceMediaFileSize(
                byAdminId,
                byUserId,
                MediaFileSizeReductionArguments.builder()
                    .media(media)
                    .mediaType(mediaType)
                    .mediaFilePath(mediaFilePath)
                    .expectedFileSize(expectedFileSize)
                    .build()
            );
        }
        MediaFileSizeReductionResult result = eventHandlerManager
            .handleEvent(
                MediaFileSizeReductionEvent.builder()
                    .mediaType(mediaType)
                    .mediaFilePath(mediaFilePath)
                    .expectedFileSize(expectedFileSize)
                    .build()
            );
        if (result == null) {
            result = mediaFileService.reduceMediaFileSize(
                mediaType,
                mediaFilePath,
                expectedFileSize
            );
        }
        return result;
    }

    public void updateMedia(
        long byAdminId,
        long byUserId,
        long mediaId,
        UpdateMediaRequest request,
        Predicate<MediaModel> validMediaCondition
    ) {
        mediaValidator.validate(mediaId, request);
        MediaModel media = mediaValidator.validateMediaId(mediaId);
        if (!isManageableMedia(media, validMediaCondition)) {
            throw new MediaNotFoundException(mediaId);
        }
        request.setFileSize(getMediaFileSize(media));
        UpdateMediaModel model = requestToModelConverter
            .toModel(request);
        MediaModel updatedMedia = mediaService.updateMedia(
            mediaId,
            model
        );
        eventHandlerManager.handleEvent(
            MediaUpdatedEvent.builder()
                .byAdminId(byAdminId)
                .byUserId(byUserId)
                .media(updatedMedia)
                .build()
        );
    }

    public void updateMedia(
        long byAdminId,
        long byUserId,
        long mediaId,
        UpdateMediaIncludeUrlRequest request,
        Predicate<MediaModel> validMediaCondition
    ) {
        mediaValidator.validate(mediaId, request);
        MediaModel media = mediaValidator.validateMediaId(mediaId);
        if (!isManageableMedia(media, validMediaCondition)) {
            throw new MediaNotFoundException(mediaId);
        }
        request.setFileSize(getMediaFileSize(media));
        UpdateMediaModel model = requestToModelConverter
            .toModel(request);
        MediaModel updatedMedia = mediaService.updateMedia(
            mediaId,
            model
        );
        eventHandlerManager.handleEvent(
            MediaUpdatedEvent.builder()
                .byAdminId(byAdminId)
                .byUserId(byUserId)
                .media(updatedMedia)
                .build()
        );
    }

    public void updateMedia(
        long byAdminId,
        long byUserId,
        String mediaName,
        UpdateMediaRequest request,
        Predicate<MediaModel> validMediaCondition
    ) {
        MediaModel media = mediaValidator
            .validateMediaNameAndGet(
                byAdminId,
                byUserId,
                mediaName
            );
        mediaValidator.validate(media.getId(), request);
        if (!isManageableMedia(media, validMediaCondition)) {
            throw new MediaNotFoundException(mediaName);
        }
        request.setFileSize(getMediaFileSize(media));
        UpdateMediaModel model = requestToModelConverter
            .toModel(request);
        MediaModel updatedMedia = mediaService.updateMedia(
            media.getId(),
            model
        );
        eventHandlerManager.handleEvent(
            MediaUpdatedEvent.builder()
                .byAdminId(byAdminId)
                .byUserId(byUserId)
                .media(updatedMedia)
                .build()
        );
    }

    public void updateMediaStatus(
        long byAdminId,
        long byUserId,
        long mediaId,
        String status
    ) {
        MediaModel media = mediaService
            .updateMediaStatus(mediaId, status);
        eventHandlerManager.handleEvent(
            MediaUpdatedEvent.builder()
                .byAdminId(byAdminId)
                .byUserId(byUserId)
                .media(media)
                .build()
        );
    }

    public void updateMediaPublic(
        long byAdminId,
        long byUserId,
        String mediaName,
        boolean isPublic,
        Predicate<MediaModel> validMediaCondition
    ) {
        MediaModel media = mediaValidator
            .validateMediaNameAndGet(
                byAdminId,
                byUserId,
                mediaName
            );
        if (!isManageableMedia(media, validMediaCondition)) {
            throw new MediaNotFoundException(mediaName);
        }
        MediaModel updatedMedia = mediaService
            .updateMediaPublicIfExists(media.getId(), isPublic);
        eventHandlerManager.handleEvent(
            MediaUpdatedEvent.builder()
                .byAdminId(byAdminId)
                .byUserId(byUserId)
                .media(updatedMedia)
                .build()
        );
    }

    public boolean isMediaPublic(
        long byAdminId,
        long byUserId,
        String mediaName,
        Predicate<MediaModel> validMediaCondition
    ) {
        MediaModel media = mediaValidator
            .validateMediaNameAndGet(
                byAdminId,
                byUserId,
                mediaName
            );
        if (!isManageableMedia(media, validMediaCondition)) {
            throw new MediaNotFoundException(mediaName);
        }
        return media.isPublicMedia();
    }

    public void saveMediaFileSizeReductionResult(
        long mediaId,
        MediaFileSizeReductionResult result,
        String mediaSlug
    ) {
        if (!result.isReduced()) {
            return;
        }
        String originalFileName = result.getOriginalSizeFileName();
        if (isNotBlank(originalFileName)) {
            mediaService.saveMediaOriginalSizeFileNameIfNotExists(
                mediaId,
                originalFileName
            );
            mediaService.saveMediaSlugIfNotExists(
                mediaId,
                originalFileName
            );
        }
        String newFileName = result.getNewFileName();
        if (isNotBlank(newFileName) && isNotBlank(mediaSlug)) {
            mediaService.saveMediaSlugIfNotExists(
                mediaId,
                mediaSlug
            );
        }
    }

    public String generateNewMediaOriginalNameIfNeed(
        String originalMediaName
    ) {
        boolean contains = mediaService
            .containsMedia(originalMediaName);
        String newName = originalMediaName;
        if (contains) {
            newName = MEDIA_FILE_TIME_FORMATTER.format(
                LocalDateTime.now(ZoneOffset.UTC)
            ) +
                "-" +
                DUPLICATED_MEDIA_COUNT.incrementAndGet() +
                "-" + originalMediaName;
        }
        return newName;
    }

    public void saveMediaOriginalNameIfNeed(
        long mediaId,
        String actualOriginalName,
        String newOriginalName
    ) {
        if (!Objects.equals(actualOriginalName, newOriginalName)) {
            mediaService.saveMediaOriginalNameMetaIfNotExists(
                mediaId,
                actualOriginalName
            );
        }
    }

    public long getMediaFileSize(MediaModel media) {
        String containerFolder = getMediaFolder(media.getTypeText());
        String fileName = media.getName();
        File mediaFilePath = fileSystemManager.getMediaFilePath(
            containerFolder,
            fileName
        );
        return mediaFilePath.exists()
            ? mediaFilePath.length()
            : media.getFileSize();
    }

    public void removeMediaById(
        long byAdminId,
        long byUserId,
        long mediaId
    ) {
        removeMediaById(
            byAdminId,
            byUserId,
            mediaId,
            settingService.isAllowPermanentlyDeleteMedia()
        );
    }

    public void removeMediaById(
        long byAdminId,
        long byUserId,
        long mediaId,
        boolean deleteFile
    ) {
        MediaModel media = mediaService.removeMedia(mediaId);
        if (deleteFile
            && DELETED.equals(media.getStatus())
        ) {
            mediaService.removeMediaPermanently(media.getId());
            deleteMediaFile(byAdminId, byUserId, media);
        }
        eventHandlerManager.handleEvent(
            MediaRemovedEvent.builder()
                .byAdminId(byAdminId)
                .byUserId(byUserId)
                .media(media)
                .build()
        );
    }

    public void removeMediaByName(
        long byAdminId,
        long byUserId,
        String mediaName
    ) {
        removeMediaByName(
            byAdminId,
            byUserId,
            mediaName,
            settingService.isAllowPermanentlyDeleteMedia()
        );
    }

    public void removeMediaByName(
        long byAdminId,
        long byUserId,
        String mediaName,
        boolean deleteFile
    ) {
        MediaModel media = mediaService.removeMedia(
            byAdminId,
            byUserId,
            mediaName
        );
        if (deleteFile
            && DELETED.equals(media.getStatus())
        ) {
            mediaService.removeMediaPermanently(media.getId());
            deleteMediaFile(byAdminId, byUserId, media);
        }
        eventHandlerManager.handleEvent(
            MediaRemovedEvent.builder()
                .byAdminId(byAdminId)
                .byUserId(byUserId)
                .media(media)
                .build()
        );
    }

    public void deleteMediaFile(
        long byAdminId,
        long byUserId,
        MediaModel media
    ) {
        String mediaUploaderName = settingService
            .getMediaUpDownloaderName();
        MediaUpDownloader mediaUpDownloader = mediaUpDownloaderManager
            .getMediaUpDownloaderByName(mediaUploaderName);
        if (mediaUpDownloader != null
            && mediaUpDownloader.isDeleteSupported()
        ) {
            mediaUpDownloader.delete(
                MediaDeleteArguments.builder()
                    .byAdminId(byAdminId)
                    .byUserId(byUserId)
                    .media(media)
                    .build()
            );
            return;
        }
        File filePath = fileSystemManager.getMediaFilePath(
            getMediaFolder(media.getTypeText()),
            media.getName()
        );
        FolderProxy.deleteFile(filePath);
    }

    @SuppressWarnings("MethodLength")
    public void getMediaByName(
        RequestArguments requestArguments,
        long byAdminId,
        long byUserId,
        String name,
        boolean exposePrivateMedia,
        Predicate<MediaModel> validMediaCondition
    ) throws Exception {
        mediaValidator.validateMediaName(name);
        MediaModel media = mediaService.getMediaByName(
            byAdminId,
            byUserId,
            name
        );
        boolean accessible = false;
        if (media != null) {
            accessible = isAccessibleNotNullMedia(
                byAdminId,
                byUserId,
                media,
                exposePrivateMedia,
                validMediaCondition
            );
            if (!accessible) {
                Boolean granted = eventHandlerManager.handleEvent(
                    CheckMediaAccessEvent.builder()
                        .requestArguments(requestArguments)
                        .byAdminId(byAdminId)
                        .byUserId(byUserId)
                        .media(media)
                        .build()
                );
                accessible = Boolean.TRUE.equals(granted);
            }
        }
        if (!accessible) {
            throw new MediaNotFoundException(name);
        }
        eventHandlerManager.handleEvent(
            ValidateMediaOwnerEvent.builder()
                .byAdminId(byAdminId)
                .byUserId(byUserId)
                .media(media)
                .build()
        );
        String mediaUploaderName = settingService
            .getMediaUpDownloaderName();
        MediaUpDownloader mediaUpDownloader = mediaUpDownloaderManager
            .getMediaUpDownloaderByName(mediaUploaderName);
        if (mediaUpDownloader != null
            && mediaUpDownloader.isDownloadSupported()
        ) {
            mediaUpDownloader.download(
                MediaDownloadArguments.builder()
                    .requestArguments(requestArguments)
                    .byAdminId(byAdminId)
                    .byUserId(byUserId)
                    .media(media)
                    .requestedName(name)
                    .exposePrivateMedia(exposePrivateMedia)
                    .validMediaCondition(validMediaCondition)
                    .build()
            );
            return;
        }
        eventHandlerManager.handleEvent(
            MediaDownloadEvent.builder()
                .requestArguments(requestArguments)
                .byAdminId(byAdminId)
                .byUserId(byUserId)
                .media(media)
                .build()
        );
        String containerFolder = getMediaFolder(media.getTypeText());
        String mediaName = media.getName();
        File resourcePath = fileSystemManager.getMediaFilePath(
            containerFolder,
            name
        );
        if (!resourcePath.exists()) {
            resourcePath = fileSystemManager.getMediaFilePath(
                containerFolder,
                mediaName
            );
        }
        if (!resourcePath.exists()) {
            throw new MediaNotFoundException(mediaName);
        }
        String extension = FolderProxy.getFileExtension(mediaName);
        ResourceRequestHandler handler = new ResourceRequestHandler(
            resourcePath.toString(),
            resourcePath.toString(),
            extension,
            inputStreamLoader,
            resourceDownloadManager
        );
        handler.handle(requestArguments);
    }

    public boolean isAccessibleMedia(
        long byAdminId,
        long byUserId,
        MediaModel media,
        boolean exposePrivateMedia,
        Predicate<MediaModel> validMediaCondition
    ) {
        if (media == null) {
            return false;
        }
        return isAccessibleNotNullMedia(
            byAdminId,
            byUserId,
            media,
            exposePrivateMedia,
            validMediaCondition
        );
    }

    public boolean isAccessibleNotNullMedia(
        long byAdminId,
        long byUserId,
        MediaModel media,
        boolean exposePrivateMedia,
        Predicate<MediaModel> validMediaCondition
    ) {
        if (isMediaOwner(byAdminId, byUserId, media)) {
            return true;
        }
        if (!media.isPublicMedia() && !exposePrivateMedia) {
            return false;
        }
        if (mediaService.isAccessToOwnerOnlyByMediaId(
            media.getId()
        )) {
            return false;
        }
        return validMediaCondition.test(media);
    }

    public boolean isManageableMedia(
        MediaModel media,
        Predicate<MediaModel> validMediaCondition
    ) {
        return media != null && validMediaCondition.test(media);
    }

    private static boolean isMediaOwner(
        long byAdminId,
        long byUserId,
        MediaModel media
    ) {
        return (byAdminId > ZERO_LONG
            && byAdminId == media.getOwnerAdminId())
            || (byUserId > ZERO_LONG
            && byUserId == media.getOwnerUserId());
    }

    public MediaDetailsModel getMediaDetailsById(
        long byAdminId,
        long byUserId,
        long mediaId,
        Predicate<MediaModel> validMediaCondition
    ) {
        MediaModel media = mediaService.getMediaById(mediaId);
        if (!isManageableMedia(media, validMediaCondition)) {
            throw new MediaNotFoundException(mediaId);
        }
        return getMediaDetailsAnyway(byAdminId, byUserId, media);
    }

    public MediaDetailsModel getMediaDetailsByName(
        long byAdminId,
        long byUserId,
        String mediaName,
        Predicate<MediaModel> validMediaCondition
    ) {
        MediaModel media = mediaService.getMediaByName(
            byAdminId,
            byUserId,
            mediaName
        );
        if (!isManageableMedia(media, validMediaCondition)) {
            throw new MediaNotFoundException(mediaName);
        }
        return getMediaDetailsAnyway(byAdminId, byUserId, media);
    }

    public MediaDetailsModel getMediaDetailsAnyway(
        long byAdminId,
        long byUserId,
        MediaModel media
    ) {
        eventHandlerManager.handleEvent(
            ValidateMediaOwnerEvent.builder()
                .byAdminId(byAdminId)
                .byUserId(byUserId)
                .media(media)
                .build()
        );
        String mediaUploaderName = settingService
            .getMediaUpDownloaderName();
        MediaUpDownloader mediaUpDownloader = mediaUpDownloaderManager
            .getMediaUpDownloaderByName(mediaUploaderName);
        MediaDetailsModel mediaDetails = null;
        if (mediaUpDownloader != null) {
            mediaDetails = mediaUpDownloader
                .getMediaDetails(byAdminId, byUserId, media);
        }
        if (mediaDetails == null) {
            mediaDetails = eventHandlerManager.handleEvent(
                GetMediaDetailsEvent.builder()
                    .byAdminId(byAdminId)
                    .byUserId(byUserId)
                    .media(media)
                    .build()
            );
        }
        if (mediaDetails == null) {
            mediaDetails = getMediaDetails(media);
        }
        return mediaDetails;
    }

    @SuppressWarnings("MethodLength")
    public MediaDetailsModel getMediaDetails(
        MediaModel media
    ) {
        int width = ZERO;
        int height = ZERO;
        long size;
        MediaType mediaType = media.getType();
        if (mediaType == MediaType.IMAGE
            || mediaType == MediaType.AVATAR
        ) {
            ImageSize imageSize = mediaService.getMediaImageSizeOrNull(
                media.getName(),
                media.getType()
            );
            if (imageSize == null) {
                File mediaFilePath = eventHandlerManager.handleEvent(
                    GetMediaFilePathEvent.builder()
                        .media(media)
                        .build()
                );
                if (mediaFilePath != null) {
                    imageSize = mediaService.getMediaImageSizeOrDefault(
                        mediaFilePath
                    );
                }
            }
            if (imageSize == null) {
                imageSize = ImageSize.ZERO;
            }
            width = imageSize.getWidth();
            height = imageSize.getHeight();
            size = imageSize.getSize();
        } else {
            String mediaTypeText = media.getTypeText();
            if (isCustomMediaType(mediaTypeText)) {
                File mediaFilePath = fileSystemManager.getMediaFilePath(
                    getMediaFolder(mediaTypeText),
                    media.getName()
                );
                size = mediaFilePath.exists()
                    ? mediaFilePath.length()
                    : -1L;
            } else {
                size = mediaService.getMediaFileLengthOrNegative(
                    mediaType,
                    media.getName()
                );
            }
            if (size < ZERO) {
                File mediaFilePath = eventHandlerManager.handleEvent(
                    GetMediaFilePathEvent.builder()
                        .media(media)
                        .build()
                );
                if (mediaFilePath != null) {
                    size = mediaService.getMediaFileLengthOrZero(
                        mediaFilePath
                    );
                }
            }
        }
        if (size < ZERO) {
            size = ZERO;
        }
        long mediaId = media.getId();
        return fromMediaModel(media)
            .width(width)
            .height(height)
            .size(size)
            .originalSizeFileName(
                mediaService.getOriginalSizeFileNameByMediaId(
                    mediaId
                )
            )
            .paymentRequired(
                mediaService.isPaymentRequiredByMediaId(mediaId)
            )
            .accessToOwnerOnly(
                mediaService.isAccessToOwnerOnlyByMediaId(mediaId)
            )
            .build();
    }

    public PaginationModel<ReplacedMediaFileResponse> getMediaReplacedFileHistory(
        long mediaId,
        Predicate<MediaModel> validMediaCondition,
        String sortOrder,
        String nextPageToken,
        String prevPageToken,
        boolean lastPage,
        int limit
    ) {
        MediaModel media = mediaService.getMediaById(mediaId);
        if (!isManageableMedia(media, validMediaCondition)) {
            throw new MediaNotFoundException(mediaId);
        }
        PaginationModel<DataMetaModel> pagination = getPaginationModelBySortOrder(
            paginationDataMetaService,
            dataMetaPaginationParameterConverter,
            DefaultDataMetaFilter
                .builder()
                .dataType(TABLE_NAME_MEDIA)
                .dataId(mediaId)
                .metaKey(META_KEY_REPLACED_FILE_NAME)
                .build(),
            sortOrder,
            nextPageToken,
            prevPageToken,
            lastPage,
            limit
        );
        return pagination.map(modelToResponseConverter::toResponse);
    }

    public PaginationModel<MediaResponse> getMediaList(
        MediaFilter filter,
        String sortOrder,
        String nextPageToken,
        String prevPageToken,
        boolean lastPage,
        int limit
    ) {
        commonValidator.validatePageSize(limit);
        PaginationModel<MediaModel> pagination = getPaginationModelBySortOrder(
            paginationMediaService,
            mediaPaginationParameterConverter,
            filter,
            sortOrder,
            nextPageToken,
            prevPageToken,
            lastPage,
            limit
        );
        return pagination.map(modelToResponseConverter::toResponse);
    }
}
