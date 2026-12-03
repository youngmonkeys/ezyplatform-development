/*
 * Copyright 2026 youngmonkeys.org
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

package org.youngmonkeys.ezyplatform.test.controller.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tvd12.ezyfox.bean.EzySingletonFactory;
import com.tvd12.ezyfox.concurrent.EzyLazyInitializer;
import com.tvd12.ezyfox.concurrent.callback.EzyResultCallback;
import com.tvd12.ezyfox.function.EzyExceptionVoid;
import com.tvd12.ezyfox.stream.EzyInputStreamLoader;
import com.tvd12.ezyhttp.client.HttpClient;
import com.tvd12.ezyhttp.client.data.DownloadFileResult;
import com.tvd12.ezyhttp.core.exception.HttpBadRequestException;
import com.tvd12.ezyhttp.core.exception.HttpNotAcceptableException;
import com.tvd12.ezyhttp.core.resources.ResourceDownloadManager;
import com.tvd12.ezyhttp.server.core.request.RequestArguments;
import com.tvd12.ezyhttp.server.core.resources.FileUploader;
import com.tvd12.test.assertion.Asserts;
import org.apache.tika.config.TikaConfig;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.slf4j.Logger;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;
import org.youngmonkeys.ezyplatform.controller.service.MediaControllerService;
import org.youngmonkeys.ezyplatform.converter.DefaultEntityToModelConverter;
import org.youngmonkeys.ezyplatform.converter.HttpModelToResponseConverter;
import org.youngmonkeys.ezyplatform.converter.HttpRequestToModelConverter;
import org.youngmonkeys.ezyplatform.data.FileMetadata;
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
import org.youngmonkeys.ezyplatform.repo.PaginationDataMetaRepository;
import org.youngmonkeys.ezyplatform.repo.PaginationMediaRepository;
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
import org.youngmonkeys.ezyplatform.validator.CommonValidator;
import org.youngmonkeys.ezyplatform.validator.MediaValidator;

import javax.servlet.AsyncContext;
import javax.servlet.ServletOutputStream;
import javax.servlet.WriteListener;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.Part;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.io.OutputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.net.InetAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.function.Predicate;

import static java.util.Collections.singletonMap;
import static org.mockito.Matchers.any;
import static org.mockito.Matchers.anyLong;
import static org.mockito.Matchers.eq;
import static org.mockito.Matchers.isA;
import static org.mockito.Matchers.same;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;
import static org.youngmonkeys.ezyplatform.constant.CommonConstants.META_KEY_REPLACED_FILE_NAME;
import static org.youngmonkeys.ezyplatform.constant.CommonConstants.ZERO_LONG;
import static org.youngmonkeys.ezyplatform.constant.CommonTableNames.TABLE_NAME_MEDIA;

public class MediaControllerServiceTest {
    private HttpClient httpClient;
    private EventHandlerManager eventHandlerManager;
    private FileSystemManager fileSystemManager;
    private EzyInputStreamLoader inputStreamLoader;
    private MediaUpDownloaderManager mediaUpDownloaderManager;
    private ObjectMapper objectMapper;
    private ResourceDownloadManager resourceDownloadManager;
    private EzySingletonFactory singletonFactory;
    private MediaService mediaService;
    private MediaFileService mediaFileService;
    private PaginationMediaService paginationMediaService;
    private SettingService settingService;
    private CommonValidator commonValidator;
    private MediaValidator mediaValidator;
    private MediaPaginationParameterConverter mediaPaginationParameterConverter;
    private HttpModelToResponseConverter modelToResponseConverter;
    private HttpRequestToModelConverter requestToModelConverter;
    private PaginationDataMetaService paginationDataMetaService;
    private DataMetaPaginationParameterConverter dataMetaPaginationParameterConverter;
    private EzyLazyInitializer<FileUploader> fileUploaderWrapper;
    private EzyLazyInitializer<TikaConfig> tika;
    private Logger logger;
    private MediaControllerService instance;

    @SuppressWarnings("unchecked")
    @BeforeMethod
    public void setup() {
        httpClient = mock(HttpClient.class);
        eventHandlerManager = mock(EventHandlerManager.class);
        fileSystemManager = mock(FileSystemManager.class);
        inputStreamLoader = mock(EzyInputStreamLoader.class);
        mediaUpDownloaderManager = mock(MediaUpDownloaderManager.class);
        objectMapper = mock(ObjectMapper.class);
        resourceDownloadManager = mock(ResourceDownloadManager.class);
        singletonFactory = mock(EzySingletonFactory.class);
        mediaService = mock(MediaService.class);
        mediaFileService = mock(MediaFileService.class);
        paginationMediaService = mock(PaginationMediaService.class);
        settingService = mock(SettingService.class);
        commonValidator = mock(CommonValidator.class);
        mediaValidator = mock(MediaValidator.class);
        mediaPaginationParameterConverter = mock(MediaPaginationParameterConverter.class);
        modelToResponseConverter = mock(HttpModelToResponseConverter.class);
        requestToModelConverter = mock(HttpRequestToModelConverter.class);
        paginationDataMetaService = mock(PaginationDataMetaService.class);
        dataMetaPaginationParameterConverter = mock(DataMetaPaginationParameterConverter.class);
        fileUploaderWrapper = mock(EzyLazyInitializer.class);
        tika = mock(EzyLazyInitializer.class);
        logger = mock(Logger.class);
        instance = new MediaControllerService(
            httpClient,
            eventHandlerManager,
            fileSystemManager,
            inputStreamLoader,
            mediaUpDownloaderManager,
            objectMapper,
            resourceDownloadManager,
            singletonFactory,
            mediaService,
            mediaFileService,
            paginationDataMetaService,
            paginationMediaService,
            settingService,
            commonValidator,
            mediaValidator,
            dataMetaPaginationParameterConverter,
            mediaPaginationParameterConverter,
            modelToResponseConverter,
            requestToModelConverter
        );
    }

    @AfterMethod
    public void verifyAll() {
        verifyNoMoreInteractions(
            httpClient,
            eventHandlerManager,
            fileSystemManager,
            inputStreamLoader,
            mediaUpDownloaderManager,
            objectMapper,
            resourceDownloadManager,
            mediaService,
            mediaFileService,
            paginationMediaService,
            settingService,
            commonValidator,
            mediaValidator,
            mediaPaginationParameterConverter,
            modelToResponseConverter,
            requestToModelConverter,
            fileUploaderWrapper,
            tika,
            logger
        );
    }

    @Test
    public void addMediaFromRequestUseMediaUpDownloaderWhenSupportedTest()
        throws Exception {
        // given
        HttpServletRequest request = mock(HttpServletRequest.class);
        HttpServletResponse response = mock(HttpServletResponse.class);
        Part filePart = mock(Part.class);
        FileUploader fileUploader = mock(FileUploader.class);
        MediaUpDownloader mediaUpDownloader = mock(MediaUpDownloader.class);
        FileMetadata fileMetadata = FileMetadata.builder()
            .mimeType("image/png")
            .extension("png")
            .mediaType(MediaType.AVATAR)
            .fileSize(123L)
            .build();
        when(settingService.getMaxUploadFileSize()).thenReturn(512L);
        when(settingService.getMediaUpDownloaderName()).thenReturn("cloud");
        when(mediaUpDownloaderManager.getMediaUpDownloaderByName("cloud"))
            .thenReturn(mediaUpDownloader);
        when(singletonFactory.getSingletonCast(FileUploader.class))
            .thenReturn(fileUploader);
        when(request.getPart("file")).thenReturn(filePart);
        when(mediaValidator.validateFilePart(filePart, true))
            .thenReturn(fileMetadata);
        when(mediaUpDownloader.isUploadSupported()).thenReturn(true);

        // when
        instance.addMedia(
            request,
            response,
            "s3",
            11L,
            22L,
            true,
            false
        );

        // then
        ArgumentCaptor<MediaUploadArguments> argumentsCaptor =
            ArgumentCaptor.forClass(MediaUploadArguments.class);
        verify(settingService).getMaxUploadFileSize();
        verify(settingService).getMediaUpDownloaderName();
        verify(mediaUpDownloaderManager).getMediaUpDownloaderByName("cloud");
        verify(singletonFactory).getSingletonCast(FileUploader.class);
        verify(request).getPart("file");
        verify(mediaValidator).validateFilePart(filePart, true);
        verify(mediaUpDownloader).isUploadSupported();
        verify(mediaUpDownloader).upload(argumentsCaptor.capture());

        MediaUploadArguments actual = argumentsCaptor.getValue();
        Asserts.assertEquals(actual.getRequest(), request);
        Asserts.assertEquals(actual.getResponse(), response);
        Asserts.assertEquals(actual.getUploadFrom(), "s3");
        Asserts.assertEquals(actual.getAction(), UploadAction.ADD);
        Asserts.assertEquals(actual.getFileMetadata(), fileMetadata);
        Asserts.assertEquals(actual.getOwnerAdminId(), 11L);
        Asserts.assertEquals(actual.getOwnerUserId(), 22L);
        Asserts.assertEquals(actual.getByAdminId(), 11L);
        Asserts.assertEquals(actual.getByUserId(), 22L);
        Asserts.assertTrue(actual.isAvatar());
        Asserts.assertTrue(!actual.isNotPublic());
        Asserts.assertEquals(actual.getFileUploader(), fileUploader);
        Asserts.assertTrue(actual.getTika() != null);

        ArgumentCaptor<MediaUploadEvent> eventCaptor =
            ArgumentCaptor.forClass(MediaUploadEvent.class);
        InOrder inOrder = inOrder(
            mediaValidator,
            mediaUpDownloaderManager,
            eventHandlerManager,
            mediaUpDownloader
        );
        inOrder.verify(mediaValidator).validateFilePart(filePart, true);
        inOrder.verify(mediaUpDownloaderManager)
            .getMediaUpDownloaderByName("cloud");
        inOrder.verify(eventHandlerManager).handleEvent(eventCaptor.capture());
        inOrder.verify(mediaUpDownloader).upload(any(MediaUploadArguments.class));
        MediaUploadEvent uploadEvent = eventCaptor.getValue();
        Asserts.assertEquals(uploadEvent.getByAdminId(), 11L);
        Asserts.assertEquals(uploadEvent.getByUserId(), 22L);
        Asserts.assertEquals(uploadEvent.getUploadFrom(), "s3");
        Asserts.assertEquals(uploadEvent.getOwnerAdminId(), 11L);
        Asserts.assertEquals(uploadEvent.getOwnerUserId(), 22L);
        Asserts.assertEquals(uploadEvent.getFileMetadata(), fileMetadata);
        Asserts.assertNull(uploadEvent.getMediaUrl());

        verifyNoMoreInteractions(
            request,
            response,
            mediaUpDownloader,
            fileUploader,
            singletonFactory
        );
    }

    @Test
    public void addMediaFromRequestUseMediaUpDownloaderWhenUploadEventRejectedTest()
        throws Exception {
        // given
        HttpServletRequest request = mock(HttpServletRequest.class);
        HttpServletResponse response = mock(HttpServletResponse.class);
        Part filePart = mock(Part.class);
        FileUploader fileUploader = mock(FileUploader.class);
        MediaUpDownloader mediaUpDownloader = mock(MediaUpDownloader.class);
        FileMetadata fileMetadata = FileMetadata.builder()
            .mimeType("image/png")
            .extension("png")
            .mediaType(MediaType.IMAGE)
            .fileSize(123L)
            .build();
        IllegalStateException rejected =
            new IllegalStateException("media limit reached");
        when(settingService.getMaxUploadFileSize()).thenReturn(512L);
        when(settingService.getMediaUpDownloaderName()).thenReturn("cloud");
        when(mediaUpDownloaderManager.getMediaUpDownloaderByName("cloud"))
            .thenReturn(mediaUpDownloader);
        when(singletonFactory.getSingletonCast(FileUploader.class))
            .thenReturn(fileUploader);
        when(request.getPart("file")).thenReturn(filePart);
        when(mediaValidator.validateFilePart(filePart, false))
            .thenReturn(fileMetadata);
        when(mediaUpDownloader.isUploadSupported()).thenReturn(true);
        when(eventHandlerManager.handleEvent(isA(MediaUploadEvent.class)))
            .thenThrow(rejected);

        // when
        Throwable e = Asserts.assertThrows(() ->
            instance.addMedia(
                request,
                response,
                "USER",
                0L,
                22L,
                false,
                false
            )
        );

        // then
        Asserts.assertEquals(e, rejected);
        verify(settingService).getMaxUploadFileSize();
        verify(settingService).getMediaUpDownloaderName();
        verify(mediaUpDownloaderManager).getMediaUpDownloaderByName("cloud");
        verify(singletonFactory).getSingletonCast(FileUploader.class);
        verify(request).getPart("file");
        verify(mediaValidator).validateFilePart(filePart, false);
        verify(singletonFactory).getSingletonsOf(MediaTypeResolver.class);
        verify(mediaUpDownloader).isUploadSupported();
        verify(eventHandlerManager).handleEvent(isA(MediaUploadEvent.class));
        verify(mediaUpDownloader, never()).upload(any());
        verifyNoMoreInteractions(
            request,
            response,
            mediaUpDownloader,
            fileUploader,
            singletonFactory
        );
    }

    @Test
    public void addMediaFromRequestWhenFileInvalidShouldNotFindMediaUpDownloaderTest()
        throws Exception {
        // given
        HttpServletRequest request = mock(HttpServletRequest.class);
        HttpServletResponse response = mock(HttpServletResponse.class);
        Part filePart = mock(Part.class);
        HttpBadRequestException invalidFile = new HttpBadRequestException(
            singletonMap("file", "invalid")
        );
        when(settingService.getMaxUploadFileSize()).thenReturn(512L);
        when(settingService.getMediaUpDownloaderName()).thenReturn("cloud");
        when(request.getPart("file")).thenReturn(filePart);
        when(mediaValidator.validateFilePart(filePart, false))
            .thenThrow(invalidFile);

        // when
        Throwable e = Asserts.assertThrows(() ->
            instance.addMedia(
                request,
                response,
                "USER",
                0L,
                22L,
                false,
                false
            )
        );

        // then
        Asserts.assertEquals(e, invalidFile);
        verify(settingService).getMaxUploadFileSize();
        verify(settingService).getMediaUpDownloaderName();
        verify(singletonFactory).getSingletonCast(FileUploader.class);
        verify(request).getPart("file");
        verify(mediaValidator).validateFilePart(filePart, false);
        verify(mediaUpDownloaderManager, never())
            .getMediaUpDownloaderByName(any());
        verify(eventHandlerManager, never()).handleEvent(any());
        verifyNoMoreInteractions(request, response, singletonFactory);
    }

    @Test
    public void addMediaFromRequestWhenUploadDisabledShouldNotSendUploadEventTest()
        throws Exception {
        // given
        HttpServletRequest request = mock(HttpServletRequest.class);
        HttpServletResponse response = mock(HttpServletResponse.class);
        Part filePart = mock(Part.class);
        FileMetadata fileMetadata = FileMetadata.builder()
            .mimeType("image/png")
            .extension("png")
            .mediaType(MediaType.IMAGE)
            .fileSize(123L)
            .build();
        when(settingService.getMaxUploadFileSize()).thenReturn(512L);
        when(settingService.getMediaUpDownloaderName()).thenReturn("local");
        when(mediaUpDownloaderManager.getMediaUpDownloaderByName("local"))
            .thenReturn(null);
        when(singletonFactory.getSingletonCast(FileUploader.class))
            .thenReturn(null);
        when(request.getPart("file")).thenReturn(filePart);
        when(mediaValidator.validateFilePart(filePart, false))
            .thenReturn(fileMetadata);

        // when
        Throwable e = Asserts.assertThrows(() ->
            instance.addMedia(
                request,
                response,
                "USER",
                0L,
                22L,
                false,
                false
            )
        );

        // then
        Asserts.assertEqualsType(e, HttpNotAcceptableException.class);
        Asserts.assertEquals(
            ((HttpNotAcceptableException) e).getData(),
            singletonMap("fileUpload", "disabled")
        );
        verify(settingService).getMaxUploadFileSize();
        verify(settingService).getMediaUpDownloaderName();
        verify(mediaUpDownloaderManager).getMediaUpDownloaderByName("local");
        verify(singletonFactory).getSingletonCast(FileUploader.class);
        verify(request).getPart("file");
        verify(mediaValidator).validateFilePart(filePart, false);
        verify(singletonFactory).getSingletonsOf(MediaTypeResolver.class);
        verify(eventHandlerManager, never()).handleEvent(any());
        verifyNoMoreInteractions(request, response, singletonFactory);
    }

    @Test
    public void addMediaFromRequestTest() throws Exception {
        // given
        HttpServletRequest request = mock(HttpServletRequest.class);
        HttpServletResponse response = mock(HttpServletResponse.class);
        AsyncContext asyncContext = mock(AsyncContext.class);
        Part filePart = mock(Part.class);
        FileUploader fileUploader = mock(FileUploader.class);
        MediaUpDownloader mediaUpDownloader = mock(MediaUpDownloader.class);
        CapturingServletOutputStream outputStream =
            new CapturingServletOutputStream();
        FileMetadata fileMetadata = FileMetadata.builder()
            .mimeType("image/png")
            .extension("png")
            .mediaType(MediaType.IMAGE)
            .fileSize(123L)
            .build();
        MediaModel mediaModel = MediaModel.builder()
            .id(99L)
            .name("stored-file.png")
            .build();
        File mediaFilePath = File.createTempFile("media-controller-", ".png");
        long maxFileSize = 2048L;
        String json = "{\"id\":99}";
        mediaFilePath.deleteOnExit();

        when(settingService.getMaxUploadFileSize()).thenReturn(maxFileSize);
        when(settingService.getMediaUpDownloaderName()).thenReturn("cloud");
        when(mediaUpDownloaderManager.getMediaUpDownloaderByName("cloud"))
            .thenReturn(mediaUpDownloader);
        when(singletonFactory.getSingletonCast(FileUploader.class))
            .thenReturn(fileUploader);
        when(mediaUpDownloader.isUploadSupported()).thenReturn(false);
        when(settingService.isAllowReduceMediaFileSize()).thenReturn(true);
        when(
            mediaFileService.reduceMediaFileSize(
                MediaType.IMAGE,
                mediaFilePath,
                ZERO_LONG
            )
        )
            .thenReturn(MediaFileSizeReductionResult.NO);
        when(request.getPart("file")).thenReturn(filePart);
        when(mediaValidator.validateFilePart(filePart, false))
            .thenReturn(fileMetadata);
        when(filePart.getSubmittedFileName()).thenReturn("banner.png");
        when(mediaService.generateMediaFileName("banner.png", "png"))
            .thenReturn("stored-file.png");
        when(mediaService.containsMedia("banner.png")).thenReturn(false);
        when(request.getAsyncContext()).thenReturn(asyncContext);
        when(
            fileSystemManager.getMediaFilePath(
                MediaType.IMAGE.getFolder(),
                "stored-file.png"
            )
        ).thenReturn(mediaFilePath);
        when(mediaService.addMedia(eq("local"), any(AddMediaModel.class)))
            .thenReturn(mediaModel);
        when(objectMapper.writeValueAsString(mediaModel)).thenReturn(json);
        when(response.getOutputStream()).thenReturn(outputStream);
        doAnswer(answer -> {
            Object[] arguments = answer.getArguments();
            File outputFile = (File) arguments[2];
            EzyExceptionVoid callback = (EzyExceptionVoid) arguments[4];
            Files.write(
                outputFile.toPath(),
                "content".getBytes(StandardCharsets.UTF_8)
            );
            callback.apply();
            return null;
        })
            .when(fileUploader)
            .accept(
                same(asyncContext),
                same(filePart),
                same(mediaFilePath),
                eq(maxFileSize),
                any(EzyExceptionVoid.class)
            );

        // when
        instance.addMedia(
            request,
            response,
            "local",
            101L,
            202L,
            false,
            true
        );

        // then
        ArgumentCaptor<AddMediaModel> addMediaCaptor =
            ArgumentCaptor.forClass(AddMediaModel.class);
        ArgumentCaptor<Object> eventCaptor =
            ArgumentCaptor.forClass(Object.class);

        verify(settingService).getMaxUploadFileSize();
        verify(settingService, times(2)).getMediaUpDownloaderName();
        verify(settingService).isAllowReduceMediaFileSize();
        verify(mediaUpDownloaderManager, times(2))
            .getMediaUpDownloaderByName("cloud");
        verify(singletonFactory).getSingletonCast(FileUploader.class);
        verify(mediaUpDownloader).isUploadSupported();
        verify(mediaUpDownloader).isReduceMediaSupported();
        verify(request).getPart("file");
        verify(mediaValidator).validateFilePart(filePart, false);
        verify(singletonFactory).getSingletonsOf(MediaTypeResolver.class);
        verify(eventHandlerManager, times(3)).handleEvent(eventCaptor.capture());
        verify(filePart).getSubmittedFileName();
        verify(mediaService).generateMediaFileName("banner.png", "png");
        verify(mediaService).containsMedia("banner.png");
        verify(request).getAsyncContext();
        verify(fileSystemManager).getMediaFilePath(
            MediaType.IMAGE.getFolder(),
            "stored-file.png"
        );
        verify(settingService).getMaxDiskUsagePercentage();
        verify(filePart).getSize();
        verify(fileUploader).accept(
            same(asyncContext),
            same(filePart),
            same(mediaFilePath),
            eq(maxFileSize),
            any(EzyExceptionVoid.class)
        );
        verify(mediaFileService).reduceMediaFileSize(
            MediaType.IMAGE,
            mediaFilePath,
            ZERO_LONG
        );
        verify(mediaService).addMedia(eq("local"), addMediaCaptor.capture());
        verify(objectMapper).writeValueAsString(mediaModel);
        verify(response).getOutputStream();

        List<Object> events = eventCaptor.getAllValues();
        Asserts.assertEquals(events.size(), 3);
        Asserts.assertTrue(events.get(0) instanceof MediaUploadEvent);
        Asserts.assertTrue(events.get(1) instanceof MediaFileSizeReductionEvent);
        Asserts.assertTrue(events.get(2) instanceof MediaUploadedEvent);

        MediaUploadEvent uploadEvent = (MediaUploadEvent) events.get(0);
        Asserts.assertEquals(uploadEvent.getUploadFrom(), "local");
        Asserts.assertEquals(uploadEvent.getOwnerAdminId(), 101L);
        Asserts.assertEquals(uploadEvent.getOwnerUserId(), 202L);
        Asserts.assertEquals(uploadEvent.getByAdminId(), 101L);
        Asserts.assertEquals(uploadEvent.getByUserId(), 202L);
        Asserts.assertEquals(uploadEvent.getFileMetadata(), fileMetadata);

        AddMediaModel addMediaModel = addMediaCaptor.getValue();
        Asserts.assertEquals(addMediaModel.getOwnerAdminId(), 101L);
        Asserts.assertEquals(addMediaModel.getOwnerUserId(), 202L);
        Asserts.assertEquals(addMediaModel.getFileName(), "stored-file.png");
        Asserts.assertEquals(addMediaModel.getOriginalFileName(), "banner.png");
        Asserts.assertEquals(addMediaModel.getMediaType(), "IMAGE");
        Asserts.assertEquals(addMediaModel.getMimeType(), "image/png");
        Asserts.assertEquals(addMediaModel.getFileSize(), 7L);
        Asserts.assertTrue(addMediaModel.isNotPublic());

        MediaFileSizeReductionEvent reductionEvent =
            (MediaFileSizeReductionEvent) events.get(1);
        Asserts.assertEquals(reductionEvent.getMediaType(), MediaType.IMAGE);
        Asserts.assertEquals(reductionEvent.getMediaFilePath(), mediaFilePath);

        MediaUploadedEvent uploadedEvent = (MediaUploadedEvent) events.get(2);
        Asserts.assertEquals(uploadedEvent.getByAdminId(), 101L);
        Asserts.assertEquals(uploadedEvent.getByUserId(), 202L);
        Asserts.assertEquals(uploadedEvent.getMedia(), mediaModel);
        Asserts.assertEquals(uploadedEvent.getMediaFilePath(), mediaFilePath);
        Asserts.assertEquals(outputStream.asString(), json);

        InOrder inOrder = inOrder(
            mediaValidator,
            eventHandlerManager,
            fileUploader,
            mediaFileService,
            mediaService
        );
        inOrder.verify(mediaValidator).validateFilePart(filePart, false);
        inOrder.verify(eventHandlerManager).handleEvent(any(MediaUploadEvent.class));
        inOrder.verify(fileUploader).accept(
            same(asyncContext),
            same(filePart),
            same(mediaFilePath),
            eq(maxFileSize),
            any(EzyExceptionVoid.class)
        );
        inOrder.verify(eventHandlerManager).handleEvent(
            any(MediaFileSizeReductionEvent.class)
        );
        inOrder.verify(mediaFileService).reduceMediaFileSize(
            MediaType.IMAGE,
            mediaFilePath,
            ZERO_LONG
        );
        inOrder.verify(mediaService).addMedia(eq("local"), any(AddMediaModel.class));
        inOrder.verify(eventHandlerManager).handleEvent(any(MediaUploadedEvent.class));

        verifyNoMoreInteractions(
            request,
            response,
            asyncContext,
            filePart,
            mediaUpDownloader,
            fileUploader,
            singletonFactory
        );
    }

    @Test
    public void addMediaFromRequestGeneratesNewOriginalNameWhenDuplicateTest()
        throws Exception {
        // given: an uploaded file whose original name already exists
        HttpServletRequest request = mock(HttpServletRequest.class);
        HttpServletResponse response = mock(HttpServletResponse.class);
        AsyncContext asyncContext = mock(AsyncContext.class);
        Part filePart = mock(Part.class);
        FileUploader fileUploader = mock(FileUploader.class);
        MediaUpDownloader mediaUpDownloader = mock(MediaUpDownloader.class);
        CapturingServletOutputStream outputStream =
            new CapturingServletOutputStream();
        FileMetadata fileMetadata = FileMetadata.builder()
            .mimeType("image/png")
            .extension("png")
            .mediaType(MediaType.IMAGE)
            .fileSize(123L)
            .build();
        MediaModel mediaModel = MediaModel.builder()
            .id(98L)
            .name("stored-duplicate.png")
            .build();
        File mediaFilePath = File.createTempFile(
            "media-controller-duplicate-",
            ".png"
        );
        long maxFileSize = 2048L;
        String json = "{\"id\":98}";
        mediaFilePath.deleteOnExit();

        when(settingService.getMaxUploadFileSize()).thenReturn(maxFileSize);
        when(settingService.getMediaUpDownloaderName()).thenReturn("cloud");
        when(mediaUpDownloaderManager.getMediaUpDownloaderByName("cloud"))
            .thenReturn(mediaUpDownloader);
        when(singletonFactory.getSingletonCast(FileUploader.class))
            .thenReturn(fileUploader);
        when(mediaUpDownloader.isUploadSupported()).thenReturn(false);
        when(settingService.isAllowReduceMediaFileSize()).thenReturn(true);
        when(
            mediaFileService.reduceMediaFileSize(
                MediaType.IMAGE,
                mediaFilePath,
                ZERO_LONG
            )
        )
            .thenReturn(MediaFileSizeReductionResult.NO);
        when(request.getPart("file")).thenReturn(filePart);
        when(mediaValidator.validateFilePart(filePart, false))
            .thenReturn(fileMetadata);
        when(filePart.getSubmittedFileName()).thenReturn("banner.png");
        when(mediaService.generateMediaFileName("banner.png", "png"))
            .thenReturn("stored-duplicate.png");
        when(mediaService.containsMedia("banner.png")).thenReturn(true);
        when(request.getAsyncContext()).thenReturn(asyncContext);
        when(
            fileSystemManager.getMediaFilePath(
                MediaType.IMAGE.getFolder(),
                "stored-duplicate.png"
            )
        ).thenReturn(mediaFilePath);
        when(mediaService.addMedia(eq("local"), any(AddMediaModel.class)))
            .thenReturn(mediaModel);
        when(objectMapper.writeValueAsString(mediaModel)).thenReturn(json);
        when(response.getOutputStream()).thenReturn(outputStream);
        doAnswer(answer -> {
            Object[] arguments = answer.getArguments();
            File outputFile = (File) arguments[2];
            EzyExceptionVoid callback = (EzyExceptionVoid) arguments[4];
            Files.write(
                outputFile.toPath(),
                "content".getBytes(StandardCharsets.UTF_8)
            );
            callback.apply();
            return null;
        })
            .when(fileUploader)
            .accept(
                same(asyncContext),
                same(filePart),
                same(mediaFilePath),
                eq(maxFileSize),
                any(EzyExceptionVoid.class)
            );

        // when: uploading a file whose original name collides with an
        // existing media
        instance.addMedia(
            request,
            response,
            "local",
            101L,
            202L,
            false,
            true
        );

        // then: the stored original name must be regenerated to a new
        // unique one instead of colliding with the existing media
        ArgumentCaptor<AddMediaModel> addMediaCaptor =
            ArgumentCaptor.forClass(AddMediaModel.class);
        ArgumentCaptor<Object> eventCaptor =
            ArgumentCaptor.forClass(Object.class);

        verify(settingService).getMaxUploadFileSize();
        verify(settingService, times(2)).getMediaUpDownloaderName();
        verify(settingService).isAllowReduceMediaFileSize();
        verify(mediaUpDownloaderManager, times(2))
            .getMediaUpDownloaderByName("cloud");
        verify(singletonFactory).getSingletonCast(FileUploader.class);
        verify(mediaUpDownloader).isUploadSupported();
        verify(mediaUpDownloader).isReduceMediaSupported();
        verify(request).getPart("file");
        verify(mediaValidator).validateFilePart(filePart, false);
        verify(singletonFactory).getSingletonsOf(MediaTypeResolver.class);
        verify(eventHandlerManager, times(3)).handleEvent(eventCaptor.capture());
        verify(filePart).getSubmittedFileName();
        verify(mediaService).generateMediaFileName("banner.png", "png");
        verify(mediaService).containsMedia("banner.png");
        verify(request).getAsyncContext();
        verify(fileSystemManager).getMediaFilePath(
            MediaType.IMAGE.getFolder(),
            "stored-duplicate.png"
        );
        verify(settingService).getMaxDiskUsagePercentage();
        verify(filePart).getSize();
        verify(fileUploader).accept(
            same(asyncContext),
            same(filePart),
            same(mediaFilePath),
            eq(maxFileSize),
            any(EzyExceptionVoid.class)
        );
        verify(mediaFileService).reduceMediaFileSize(
            MediaType.IMAGE,
            mediaFilePath,
            ZERO_LONG
        );
        verify(mediaService).addMedia(eq("local"), addMediaCaptor.capture());
        verify(objectMapper).writeValueAsString(mediaModel);
        verify(response).getOutputStream();

        AddMediaModel addMediaModel = addMediaCaptor.getValue();
        String newOriginalName = addMediaModel.getOriginalFileName();
        Asserts.assertTrue(!"banner.png".equals(newOriginalName));
        Asserts.assertTrue(newOriginalName.endsWith("-banner.png"));
        Asserts.assertTrue(
            newOriginalName.matches("\\d{17}Z-\\d+-banner\\.png")
        );
        verify(mediaService)
            .saveMediaOriginalNameMetaIfNotExists(98L, "banner.png");

        verifyNoMoreInteractions(
            request,
            response,
            asyncContext,
            filePart,
            mediaUpDownloader,
            fileUploader,
            singletonFactory
        );
    }

    @Test
    public void addMediaFromRequestShouldUseFirstPartWhenFilePartIsNullTest()
        throws Exception {
        // given
        HttpServletRequest request = mock(HttpServletRequest.class);
        HttpServletResponse response = mock(HttpServletResponse.class);
        AsyncContext asyncContext = mock(AsyncContext.class);
        Part filePart = mock(Part.class);
        FileUploader fileUploader = mock(FileUploader.class);
        MediaUpDownloader mediaUpDownloader = mock(MediaUpDownloader.class);
        CapturingServletOutputStream outputStream =
            new CapturingServletOutputStream();
        FileMetadata fileMetadata = FileMetadata.builder()
            .mimeType("image/png")
            .extension("png")
            .mediaType(MediaType.IMAGE)
            .fileSize(123L)
            .build();
        MediaModel mediaModel = MediaModel.builder()
            .id(100L)
            .name("stored-first-part.png")
            .build();
        File mediaFilePath = File.createTempFile(
            "media-controller-first-part-",
            ".png"
        );
        long maxFileSize = 4096L;
        String json = "{\"id\":100}";
        mediaFilePath.deleteOnExit();

        when(settingService.getMaxUploadFileSize()).thenReturn(maxFileSize);
        when(settingService.getMediaUpDownloaderName()).thenReturn("cloud");
        when(mediaUpDownloaderManager.getMediaUpDownloaderByName("cloud"))
            .thenReturn(mediaUpDownloader);
        when(singletonFactory.getSingletonCast(FileUploader.class))
            .thenReturn(fileUploader);
        when(mediaUpDownloader.isUploadSupported()).thenReturn(false);
        when(settingService.isAllowReduceMediaFileSize()).thenReturn(true);
        when(
            mediaFileService.reduceMediaFileSize(
                MediaType.IMAGE,
                mediaFilePath,
                ZERO_LONG
            )
        )
            .thenReturn(MediaFileSizeReductionResult.NO);
        when(request.getPart("file")).thenReturn(null);
        when(request.getParts()).thenReturn(Collections.singletonList(filePart));
        when(mediaValidator.validateFilePart(filePart, false))
            .thenReturn(fileMetadata);
        when(filePart.getSubmittedFileName()).thenReturn("first-part.png");
        when(mediaService.generateMediaFileName("first-part.png", "png"))
            .thenReturn("stored-first-part.png");
        when(mediaService.containsMedia("first-part.png")).thenReturn(false);
        when(request.getAsyncContext()).thenReturn(asyncContext);
        when(
            fileSystemManager.getMediaFilePath(
                MediaType.IMAGE.getFolder(),
                "stored-first-part.png"
            )
        ).thenReturn(mediaFilePath);
        when(mediaService.addMedia(eq("local"), any(AddMediaModel.class)))
            .thenReturn(mediaModel);
        when(objectMapper.writeValueAsString(mediaModel)).thenReturn(json);
        when(response.getOutputStream()).thenReturn(outputStream);
        doAnswer(answer -> {
            Object[] arguments = answer.getArguments();
            File outputFile = (File) arguments[2];
            EzyExceptionVoid callback = (EzyExceptionVoid) arguments[4];
            Files.write(
                outputFile.toPath(),
                "fallback".getBytes(StandardCharsets.UTF_8)
            );
            callback.apply();
            return null;
        })
            .when(fileUploader)
            .accept(
                same(asyncContext),
                same(filePart),
                same(mediaFilePath),
                eq(maxFileSize),
                any(EzyExceptionVoid.class)
            );

        // when
        instance.addMedia(
            request,
            response,
            "local",
            101L,
            202L,
            false,
            true
        );

        // then
        ArgumentCaptor<AddMediaModel> addMediaCaptor =
            ArgumentCaptor.forClass(AddMediaModel.class);
        ArgumentCaptor<Object> eventCaptor =
            ArgumentCaptor.forClass(Object.class);

        verify(settingService).getMaxUploadFileSize();
        verify(settingService, times(2)).getMediaUpDownloaderName();
        verify(settingService).isAllowReduceMediaFileSize();
        verify(mediaUpDownloaderManager, times(2))
            .getMediaUpDownloaderByName("cloud");
        verify(singletonFactory).getSingletonCast(FileUploader.class);
        verify(mediaUpDownloader).isUploadSupported();
        verify(mediaUpDownloader).isReduceMediaSupported();
        verify(request).getPart("file");
        verify(request).getParts();
        verify(mediaValidator).validateFilePart(filePart, false);
        verify(singletonFactory).getSingletonsOf(MediaTypeResolver.class);
        verify(eventHandlerManager, times(3)).handleEvent(eventCaptor.capture());
        verify(filePart).getSubmittedFileName();
        verify(mediaService).generateMediaFileName("first-part.png", "png");
        verify(mediaService).containsMedia("first-part.png");
        verify(request).getAsyncContext();
        verify(fileSystemManager).getMediaFilePath(
            MediaType.IMAGE.getFolder(),
            "stored-first-part.png"
        );
        verify(settingService).getMaxDiskUsagePercentage();
        verify(filePart).getSize();
        verify(fileUploader).accept(
            same(asyncContext),
            same(filePart),
            same(mediaFilePath),
            eq(maxFileSize),
            any(EzyExceptionVoid.class)
        );
        verify(mediaFileService).reduceMediaFileSize(
            MediaType.IMAGE,
            mediaFilePath,
            ZERO_LONG
        );
        verify(mediaService).addMedia(eq("local"), addMediaCaptor.capture());
        verify(objectMapper).writeValueAsString(mediaModel);
        verify(response).getOutputStream();

        AddMediaModel addMediaModel = addMediaCaptor.getValue();
        Asserts.assertEquals(
            addMediaModel.getFileName(),
            "stored-first-part.png"
        );
        Asserts.assertEquals(
            addMediaModel.getOriginalFileName(),
            "first-part.png"
        );
        Asserts.assertEquals(addMediaModel.getMediaType(), "IMAGE");
        Asserts.assertEquals(addMediaModel.getMimeType(), "image/png");
        Asserts.assertEquals(addMediaModel.getFileSize(), 8L);

        List<Object> events = eventCaptor.getAllValues();
        Asserts.assertEquals(events.size(), 3);
        Asserts.assertTrue(events.get(0) instanceof MediaUploadEvent);
        Asserts.assertTrue(events.get(1) instanceof MediaFileSizeReductionEvent);
        Asserts.assertTrue(events.get(2) instanceof MediaUploadedEvent);
        Asserts.assertEquals(outputStream.asString(), json);

        verifyNoMoreInteractions(
            request,
            response,
            asyncContext,
            filePart,
            mediaUpDownloader,
            fileUploader,
            singletonFactory
        );
    }

    @Test
    public void replaceMediaFromRequestUseMediaUpDownloaderWhenSupportedTest()
        throws Exception {
        // given
        HttpServletRequest request = mock(HttpServletRequest.class);
        HttpServletResponse response = mock(HttpServletResponse.class);
        Part filePart = mock(Part.class);
        FileUploader fileUploader = mock(FileUploader.class);
        MediaUpDownloader mediaUpDownloader = mock(MediaUpDownloader.class);
        @SuppressWarnings("unchecked")
        Predicate<MediaModel> validMediaCondition = mock(Predicate.class);
        FileMetadata fileMetadata = FileMetadata.builder()
            .mimeType("image/png")
            .extension("png")
            .mediaType(MediaType.AVATAR)
            .fileSize(456L)
            .build();
        MediaModel media = MediaModel.builder()
            .id(456L)
            .name("avatar.png")
            .uploadFrom("s3")
            .type(MediaType.AVATAR)
            .ownerAdminId(11L)
            .ownerUserId(22L)
            .publicMedia(false)
            .build();
        when(mediaService.getMediaById(456L)).thenReturn(media);
        when(validMediaCondition.test(media)).thenReturn(true);
        when(settingService.getMediaUpDownloaderName()).thenReturn("cloud");
        when(mediaUpDownloaderManager.getMediaUpDownloaderByName("cloud"))
            .thenReturn(mediaUpDownloader);
        when(singletonFactory.getSingletonCast(FileUploader.class))
            .thenReturn(fileUploader);
        when(request.getPart("file")).thenReturn(filePart);
        when(mediaValidator.validateFilePart(filePart, true))
            .thenReturn(fileMetadata);
        when(mediaUpDownloader.isUploadSupported()).thenReturn(true);

        // when
        instance.replaceMedia(
            request,
            response,
            33L,
            44L,
            456L,
            validMediaCondition
        );

        // then
        ArgumentCaptor<MediaUploadArguments> argumentsCaptor =
            ArgumentCaptor.forClass(MediaUploadArguments.class);
        verify(mediaService).getMediaById(456L);
        verify(validMediaCondition).test(media);
        verify(settingService).getMediaUpDownloaderName();
        verify(mediaUpDownloaderManager).getMediaUpDownloaderByName("cloud");
        verify(singletonFactory).getSingletonCast(FileUploader.class);
        verify(request).getPart("file");
        verify(mediaValidator).validateFilePart(filePart, true);
        verify(mediaUpDownloader).isUploadSupported();
        verify(mediaUpDownloader).upload(argumentsCaptor.capture());

        MediaUploadArguments actual = argumentsCaptor.getValue();
        Asserts.assertEquals(actual.getRequest(), request);
        Asserts.assertEquals(actual.getResponse(), response);
        Asserts.assertEquals(actual.getUploadFrom(), "s3");
        Asserts.assertEquals(actual.getAction(), UploadAction.REPLACE);
        Asserts.assertEquals(actual.getFileMetadata(), fileMetadata);
        Asserts.assertEquals(actual.getMediaId(), 456L);
        Asserts.assertEquals(actual.getOwnerAdminId(), 11L);
        Asserts.assertEquals(actual.getOwnerUserId(), 22L);
        Asserts.assertEquals(actual.getByAdminId(), 33L);
        Asserts.assertEquals(actual.getByUserId(), 44L);
        Asserts.assertTrue(actual.isAvatar());
        Asserts.assertTrue(actual.isNotPublic());
        Asserts.assertEquals(actual.getFileUploader(), fileUploader);
        Asserts.assertTrue(actual.getTika() != null);

        ArgumentCaptor<MediaUploadEvent> eventCaptor =
            ArgumentCaptor.forClass(MediaUploadEvent.class);
        InOrder inOrder = inOrder(
            mediaValidator,
            mediaUpDownloaderManager,
            eventHandlerManager,
            mediaUpDownloader
        );
        inOrder.verify(mediaValidator).validateFilePart(filePart, true);
        inOrder.verify(mediaUpDownloaderManager)
            .getMediaUpDownloaderByName("cloud");
        inOrder.verify(eventHandlerManager).handleEvent(eventCaptor.capture());
        inOrder.verify(mediaUpDownloader).upload(any(MediaUploadArguments.class));
        MediaUploadEvent uploadEvent = eventCaptor.getValue();
        Asserts.assertEquals(uploadEvent.getByAdminId(), 33L);
        Asserts.assertEquals(uploadEvent.getByUserId(), 44L);
        Asserts.assertEquals(uploadEvent.getUploadFrom(), "s3");
        Asserts.assertEquals(uploadEvent.getOwnerAdminId(), 11L);
        Asserts.assertEquals(uploadEvent.getOwnerUserId(), 22L);
        Asserts.assertEquals(uploadEvent.getMedia(), media);
        Asserts.assertEquals(uploadEvent.getFileMetadata(), fileMetadata);

        verifyNoMoreInteractions(
            request,
            response,
            mediaUpDownloader,
            fileUploader,
            validMediaCondition,
            singletonFactory
        );
    }

    @Test
    public void replaceMediaFromRequestWhenFileInvalidShouldNotFindMediaUpDownloaderTest()
        throws Exception {
        // given
        HttpServletRequest request = mock(HttpServletRequest.class);
        HttpServletResponse response = mock(HttpServletResponse.class);
        Part filePart = mock(Part.class);
        @SuppressWarnings("unchecked")
        Predicate<MediaModel> validMediaCondition = mock(Predicate.class);
        MediaModel media = MediaModel.builder()
            .id(456L)
            .name("image.png")
            .uploadFrom("USER")
            .type(MediaType.IMAGE)
            .ownerUserId(22L)
            .build();
        HttpBadRequestException invalidFile = new HttpBadRequestException(
            singletonMap("file", "invalid")
        );
        when(mediaService.getMediaById(456L)).thenReturn(media);
        when(validMediaCondition.test(media)).thenReturn(true);
        when(settingService.getMediaUpDownloaderName()).thenReturn("cloud");
        when(request.getPart("file")).thenReturn(filePart);
        when(mediaValidator.validateFilePart(filePart, false))
            .thenThrow(invalidFile);

        // when
        Throwable e = Asserts.assertThrows(() ->
            instance.replaceMedia(
                request,
                response,
                0L,
                22L,
                456L,
                validMediaCondition
            )
        );

        // then
        Asserts.assertEquals(e, invalidFile);
        verify(mediaService).getMediaById(456L);
        verify(validMediaCondition).test(media);
        verify(settingService).getMediaUpDownloaderName();
        verify(singletonFactory).getSingletonCast(FileUploader.class);
        verify(request).getPart("file");
        verify(mediaValidator).validateFilePart(filePart, false);
        verify(mediaUpDownloaderManager, never())
            .getMediaUpDownloaderByName(any());
        verify(eventHandlerManager, never()).handleEvent(any());
        verifyNoMoreInteractions(
            request,
            response,
            validMediaCondition,
            singletonFactory
        );
    }

    @Test
    public void replaceMediaFromRequestWhenUploadDisabledShouldNotSendUploadEventTest()
        throws Exception {
        // given
        HttpServletRequest request = mock(HttpServletRequest.class);
        HttpServletResponse response = mock(HttpServletResponse.class);
        Part filePart = mock(Part.class);
        @SuppressWarnings("unchecked")
        Predicate<MediaModel> validMediaCondition = mock(Predicate.class);
        MediaModel media = MediaModel.builder()
            .id(456L)
            .name("image.png")
            .uploadFrom("USER")
            .type(MediaType.IMAGE)
            .ownerUserId(22L)
            .build();
        FileMetadata fileMetadata = FileMetadata.builder()
            .mimeType("image/png")
            .extension("png")
            .mediaType(MediaType.IMAGE)
            .fileSize(123L)
            .build();
        when(mediaService.getMediaById(456L)).thenReturn(media);
        when(validMediaCondition.test(media)).thenReturn(true);
        when(settingService.getMediaUpDownloaderName()).thenReturn("local");
        when(mediaUpDownloaderManager.getMediaUpDownloaderByName("local"))
            .thenReturn(null);
        when(singletonFactory.getSingletonCast(FileUploader.class))
            .thenReturn(null);
        when(request.getPart("file")).thenReturn(filePart);
        when(mediaValidator.validateFilePart(filePart, false))
            .thenReturn(fileMetadata);

        // when
        Throwable e = Asserts.assertThrows(() ->
            instance.replaceMedia(
                request,
                response,
                0L,
                22L,
                456L,
                validMediaCondition
            )
        );

        // then
        Asserts.assertEqualsType(e, HttpNotAcceptableException.class);
        Asserts.assertEquals(
            ((HttpNotAcceptableException) e).getData(),
            singletonMap("fileUpload", "disabled")
        );
        verify(mediaService).getMediaById(456L);
        verify(validMediaCondition).test(media);
        verify(settingService).getMediaUpDownloaderName();
        verify(mediaUpDownloaderManager).getMediaUpDownloaderByName("local");
        verify(singletonFactory).getSingletonCast(FileUploader.class);
        verify(request).getPart("file");
        verify(mediaValidator).validateFilePart(filePart, false);
        verify(singletonFactory).getSingletonsOf(MediaTypeResolver.class);
        verify(eventHandlerManager, never()).handleEvent(any());
        verifyNoMoreInteractions(
            request,
            response,
            validMediaCondition,
            singletonFactory
        );
    }

    @Test
    public void replaceMediaFromRequestTest() throws Exception {
        // given
        HttpServletRequest request = mock(HttpServletRequest.class);
        HttpServletResponse response = mock(HttpServletResponse.class);
        AsyncContext asyncContext = mock(AsyncContext.class);
        Part filePart = mock(Part.class);
        FileUploader fileUploader = mock(FileUploader.class);
        MediaUpDownloader mediaUpDownloader = mock(MediaUpDownloader.class);
        @SuppressWarnings("unchecked")
        Predicate<MediaModel> validMediaCondition = mock(Predicate.class);
        CapturingServletOutputStream outputStream =
            new CapturingServletOutputStream();
        MediaModel media = MediaModel.builder()
            .id(654L)
            .name("cover.png")
            .uploadFrom("local")
            .type(MediaType.IMAGE)
            .ownerAdminId(111L)
            .ownerUserId(222L)
            .publicMedia(false)
            .build();
        FileMetadata fileMetadata = FileMetadata.builder()
            .mimeType("image/webp")
            .extension("webp")
            .mediaType(MediaType.IMAGE)
            .fileSize(333L)
            .build();
        MediaModel replacedMedia = MediaModel.builder()
            .id(654L)
            .name("cover.png")
            .build();
        File mediaFilePath = File.createTempFile("replace-media-", ".webp");
        String json = "{\"id\":654}";
        mediaFilePath.deleteOnExit();

        when(mediaService.getMediaById(654L)).thenReturn(media);
        when(validMediaCondition.test(media)).thenReturn(true);
        when(settingService.getMediaUpDownloaderName()).thenReturn("cloud");
        when(mediaUpDownloaderManager.getMediaUpDownloaderByName("cloud"))
            .thenReturn(mediaUpDownloader);
        when(singletonFactory.getSingletonCast(FileUploader.class))
            .thenReturn(fileUploader);
        when(mediaUpDownloader.isUploadSupported()).thenReturn(false);
        when(settingService.isAllowReduceMediaFileSize()).thenReturn(true);
        when(
            mediaFileService.reduceMediaFileSize(
                MediaType.IMAGE,
                mediaFilePath,
                ZERO_LONG
            )
        )
            .thenReturn(MediaFileSizeReductionResult.NO);
        when(request.getPart("file")).thenReturn(filePart);
        when(mediaValidator.validateFilePart(filePart, false))
            .thenReturn(fileMetadata);
        when(request.getAsyncContext()).thenReturn(asyncContext);
        when(
            fileSystemManager.getMediaFilePath(
                MediaType.IMAGE.getFolder(),
                "cover.png"
            )
        ).thenReturn(mediaFilePath);
        when(settingService.getMaxUploadFileSize()).thenReturn(4096L);
        when(mediaService.replaceMedia(any(ReplaceMediaModel.class)))
            .thenReturn(replacedMedia);
        when(objectMapper.writeValueAsString(replacedMedia)).thenReturn(json);
        when(response.getOutputStream()).thenReturn(outputStream);
        doAnswer(answer -> {
            Object[] arguments = answer.getArguments();
            File outputFile = (File) arguments[2];
            EzyExceptionVoid callback = (EzyExceptionVoid) arguments[4];
            Files.write(
                outputFile.toPath(),
                "new-content".getBytes(StandardCharsets.UTF_8)
            );
            callback.apply();
            return null;
        })
            .when(fileUploader)
            .accept(
                same(asyncContext),
                same(filePart),
                same(mediaFilePath),
                eq(4096L),
                any(EzyExceptionVoid.class)
            );

        // when
        instance.replaceMedia(
            request,
            response,
            77L,
            88L,
            654L,
            validMediaCondition
        );

        // then
        ArgumentCaptor<ReplaceMediaModel> replaceMediaCaptor =
            ArgumentCaptor.forClass(ReplaceMediaModel.class);
        ArgumentCaptor<Object> eventCaptor =
            ArgumentCaptor.forClass(Object.class);

        verify(mediaService).getMediaById(654L);
        verify(validMediaCondition).test(media);
        verify(settingService, times(2)).getMediaUpDownloaderName();
        verify(settingService).isAllowReduceMediaFileSize();
        verify(mediaUpDownloaderManager, times(2))
            .getMediaUpDownloaderByName("cloud");
        verify(singletonFactory).getSingletonCast(FileUploader.class);
        verify(mediaUpDownloader).isUploadSupported();
        verify(mediaUpDownloader).isReduceMediaSupported();
        verify(request).getPart("file");
        verify(mediaValidator).validateFilePart(filePart, false);
        verify(singletonFactory).getSingletonsOf(MediaTypeResolver.class);
        verify(eventHandlerManager, times(3)).handleEvent(eventCaptor.capture());
        verify(request).getAsyncContext();
        verify(fileSystemManager).getMediaFilePath(
            MediaType.IMAGE.getFolder(),
            "cover.png"
        );
        verify(settingService).isAllowKeepingReplacedMedia();
        verify(settingService).getMaxUploadFileSize();
        verify(settingService).getMaxDiskUsagePercentage();
        verify(filePart).getSize();
        verify(fileUploader).accept(
            same(asyncContext),
            same(filePart),
            same(mediaFilePath),
            eq(4096L),
            any(EzyExceptionVoid.class)
        );
        verify(mediaFileService).reduceMediaFileSize(
            MediaType.IMAGE,
            mediaFilePath,
            ZERO_LONG
        );
        verify(mediaService).replaceMedia(replaceMediaCaptor.capture());
        verify(objectMapper).writeValueAsString(replacedMedia);
        verify(response).getOutputStream();

        List<Object> events = eventCaptor.getAllValues();
        Asserts.assertEquals(events.size(), 3);
        Asserts.assertTrue(events.get(0) instanceof MediaUploadEvent);
        Asserts.assertTrue(events.get(1) instanceof MediaFileSizeReductionEvent);
        Asserts.assertTrue(events.get(2) instanceof MediaReplacedEvent);

        MediaUploadEvent uploadEvent = (MediaUploadEvent) events.get(0);
        Asserts.assertEquals(uploadEvent.getUploadFrom(), "local");
        Asserts.assertEquals(uploadEvent.getOwnerAdminId(), 111L);
        Asserts.assertEquals(uploadEvent.getOwnerUserId(), 222L);
        Asserts.assertEquals(uploadEvent.getByAdminId(), 77L);
        Asserts.assertEquals(uploadEvent.getByUserId(), 88L);
        Asserts.assertEquals(uploadEvent.getMedia(), media);
        Asserts.assertEquals(uploadEvent.getFileMetadata(), fileMetadata);

        ReplaceMediaModel replaceMediaModel = replaceMediaCaptor.getValue();
        Asserts.assertEquals(replaceMediaModel.getMediaId(), 654L);
        Asserts.assertNull(replaceMediaModel.getOriginalFileName());
        Asserts.assertEquals(replaceMediaModel.getMediaType(), "IMAGE");
        Asserts.assertEquals(replaceMediaModel.getMimeType(), "image/webp");
        Asserts.assertEquals(replaceMediaModel.getFileSize(), 11L);

        MediaFileSizeReductionEvent reductionEvent =
            (MediaFileSizeReductionEvent) events.get(1);
        Asserts.assertEquals(reductionEvent.getMediaType(), MediaType.IMAGE);
        Asserts.assertEquals(reductionEvent.getMediaFilePath(), mediaFilePath);

        MediaReplacedEvent replacedEvent = (MediaReplacedEvent) events.get(2);
        Asserts.assertEquals(replacedEvent.getByAdminId(), 77L);
        Asserts.assertEquals(replacedEvent.getByUserId(), 88L);
        Asserts.assertEquals(replacedEvent.getMedia(), replacedMedia);
        Asserts.assertEquals(replacedEvent.getMediaFilePath(), mediaFilePath);
        Asserts.assertEquals(outputStream.asString(), json);

        InOrder inOrder = inOrder(
            mediaValidator,
            eventHandlerManager,
            fileUploader,
            mediaFileService,
            mediaService,
            settingService
        );
        inOrder.verify(mediaValidator).validateFilePart(filePart, false);
        inOrder.verify(eventHandlerManager).handleEvent(any(MediaUploadEvent.class));
        inOrder.verify(settingService).getMaxUploadFileSize();
        inOrder.verify(fileUploader).accept(
            same(asyncContext),
            same(filePart),
            same(mediaFilePath),
            eq(4096L),
            any(EzyExceptionVoid.class)
        );
        inOrder.verify(eventHandlerManager).handleEvent(
            any(MediaFileSizeReductionEvent.class)
        );
        inOrder.verify(mediaFileService).reduceMediaFileSize(
            MediaType.IMAGE,
            mediaFilePath,
            ZERO_LONG
        );
        inOrder.verify(mediaService).replaceMedia(any(ReplaceMediaModel.class));
        inOrder.verify(eventHandlerManager).handleEvent(any(MediaReplacedEvent.class));

        verifyNoMoreInteractions(
            request,
            response,
            asyncContext,
            filePart,
            mediaUpDownloader,
            fileUploader,
            validMediaCondition,
            singletonFactory
        );
    }

    @Test
    public void replaceMediaFromRequestShouldPassMediaToMediaUpDownloaderReductionTest()
        throws Exception {
        // given: the up-downloader does not handle uploading but handles
        // reducing media file size, and the media already exists
        HttpServletRequest request = mock(HttpServletRequest.class);
        HttpServletResponse response = mock(HttpServletResponse.class);
        AsyncContext asyncContext = mock(AsyncContext.class);
        Part filePart = mock(Part.class);
        FileUploader fileUploader = mock(FileUploader.class);
        MediaUpDownloader mediaUpDownloader = mock(MediaUpDownloader.class);
        @SuppressWarnings("unchecked")
        Predicate<MediaModel> validMediaCondition = mock(Predicate.class);
        CapturingServletOutputStream outputStream =
            new CapturingServletOutputStream();
        MediaModel media = MediaModel.builder()
            .id(655L)
            .name("banner.png")
            .uploadFrom("local")
            .type(MediaType.IMAGE)
            .ownerAdminId(111L)
            .ownerUserId(222L)
            .publicMedia(true)
            .build();
        FileMetadata fileMetadata = FileMetadata.builder()
            .mimeType("image/png")
            .extension("png")
            .mediaType(MediaType.IMAGE)
            .fileSize(333L)
            .build();
        MediaModel replacedMedia = MediaModel.builder()
            .id(655L)
            .name("banner.png")
            .build();
        File mediaFilePath = File.createTempFile("replace-media-reduce-", ".png");
        String json = "{\"id\":655}";
        mediaFilePath.deleteOnExit();

        when(mediaService.getMediaById(655L)).thenReturn(media);
        when(validMediaCondition.test(media)).thenReturn(true);
        when(settingService.getMediaUpDownloaderName()).thenReturn("cloud");
        when(mediaUpDownloaderManager.getMediaUpDownloaderByName("cloud"))
            .thenReturn(mediaUpDownloader);
        when(singletonFactory.getSingletonCast(FileUploader.class))
            .thenReturn(fileUploader);
        when(mediaUpDownloader.isUploadSupported()).thenReturn(false);
        when(mediaUpDownloader.isReduceMediaSupported()).thenReturn(true);
        when(
            mediaUpDownloader.reduceMediaFileSize(
                eq(111L),
                eq(222L),
                any(MediaFileSizeReductionArguments.class)
            )
        ).thenReturn(MediaFileSizeReductionResult.NO);
        when(settingService.isAllowReduceMediaFileSize()).thenReturn(true);
        when(request.getPart("file")).thenReturn(filePart);
        when(mediaValidator.validateFilePart(filePart, false))
            .thenReturn(fileMetadata);
        when(request.getAsyncContext()).thenReturn(asyncContext);
        when(
            fileSystemManager.getMediaFilePath(
                MediaType.IMAGE.getFolder(),
                "banner.png"
            )
        ).thenReturn(mediaFilePath);
        when(settingService.getMaxUploadFileSize()).thenReturn(4096L);
        when(mediaService.replaceMedia(any(ReplaceMediaModel.class)))
            .thenReturn(replacedMedia);
        when(objectMapper.writeValueAsString(replacedMedia)).thenReturn(json);
        when(response.getOutputStream()).thenReturn(outputStream);
        doAnswer(answer -> {
            Object[] arguments = answer.getArguments();
            File outputFile = (File) arguments[2];
            EzyExceptionVoid callback = (EzyExceptionVoid) arguments[4];
            Files.write(
                outputFile.toPath(),
                "new-content".getBytes(StandardCharsets.UTF_8)
            );
            callback.apply();
            return null;
        })
            .when(fileUploader)
            .accept(
                same(asyncContext),
                same(filePart),
                same(mediaFilePath),
                eq(4096L),
                any(EzyExceptionVoid.class)
            );

        // when
        instance.replaceMedia(
            request,
            response,
            77L,
            88L,
            655L,
            validMediaCondition
        );

        // then: the up-downloader knows which media is being reduced
        ArgumentCaptor<MediaFileSizeReductionArguments> argumentsCaptor =
            ArgumentCaptor.forClass(MediaFileSizeReductionArguments.class);
        ArgumentCaptor<Object> eventCaptor =
            ArgumentCaptor.forClass(Object.class);

        verify(mediaService).getMediaById(655L);
        verify(validMediaCondition).test(media);
        verify(settingService, times(2)).getMediaUpDownloaderName();
        verify(settingService).isAllowReduceMediaFileSize();
        verify(mediaUpDownloaderManager, times(2))
            .getMediaUpDownloaderByName("cloud");
        verify(singletonFactory).getSingletonCast(FileUploader.class);
        verify(mediaUpDownloader).isUploadSupported();
        verify(mediaUpDownloader).isReduceMediaSupported();
        verify(mediaUpDownloader).reduceMediaFileSize(
            eq(111L),
            eq(222L),
            argumentsCaptor.capture()
        );
        verify(request).getPart("file");
        verify(mediaValidator).validateFilePart(filePart, false);
        verify(singletonFactory).getSingletonsOf(MediaTypeResolver.class);
        verify(eventHandlerManager, times(2)).handleEvent(eventCaptor.capture());
        verify(request).getAsyncContext();
        verify(fileSystemManager).getMediaFilePath(
            MediaType.IMAGE.getFolder(),
            "banner.png"
        );
        verify(settingService).isAllowKeepingReplacedMedia();
        verify(settingService).getMaxUploadFileSize();
        verify(settingService).getMaxDiskUsagePercentage();
        verify(filePart).getSize();
        verify(fileUploader).accept(
            same(asyncContext),
            same(filePart),
            same(mediaFilePath),
            eq(4096L),
            any(EzyExceptionVoid.class)
        );
        verify(mediaService).replaceMedia(any(ReplaceMediaModel.class));
        verify(objectMapper).writeValueAsString(replacedMedia);
        verify(response).getOutputStream();

        MediaFileSizeReductionArguments arguments = argumentsCaptor.getValue();
        Asserts.assertEquals(arguments.getMedia(), media);
        Asserts.assertEquals(arguments.getMediaType(), MediaType.IMAGE);
        Asserts.assertEquals(arguments.getMediaFilePath(), mediaFilePath);
        Asserts.assertEquals(arguments.getExpectedFileSize(), ZERO_LONG);

        List<Object> events = eventCaptor.getAllValues();
        Asserts.assertTrue(events.get(0) instanceof MediaUploadEvent);
        Asserts.assertTrue(events.get(1) instanceof MediaReplacedEvent);
        Asserts.assertEquals(outputStream.asString(), json);

        verifyNoMoreInteractions(
            request,
            response,
            asyncContext,
            filePart,
            mediaUpDownloader,
            fileUploader,
            validMediaCondition,
            singletonFactory
        );
    }

    @Test
    public void replaceMediaFromRequestShouldUseFirstPartWhenFilePartIsNullTest()
        throws Exception {
        // given
        HttpServletRequest request = mock(HttpServletRequest.class);
        HttpServletResponse response = mock(HttpServletResponse.class);
        AsyncContext asyncContext = mock(AsyncContext.class);
        Part filePart = mock(Part.class);
        FileUploader fileUploader = mock(FileUploader.class);
        MediaUpDownloader mediaUpDownloader = mock(MediaUpDownloader.class);
        @SuppressWarnings("unchecked")
        Predicate<MediaModel> validMediaCondition = mock(Predicate.class);
        CapturingServletOutputStream outputStream =
            new CapturingServletOutputStream();
        MediaModel media = MediaModel.builder()
            .id(655L)
            .name("cover-fallback.png")
            .uploadFrom("local")
            .type(MediaType.IMAGE)
            .ownerAdminId(111L)
            .ownerUserId(222L)
            .publicMedia(false)
            .build();
        FileMetadata fileMetadata = FileMetadata.builder()
            .mimeType("image/png")
            .extension("png")
            .mediaType(MediaType.IMAGE)
            .fileSize(333L)
            .build();
        MediaModel replacedMedia = MediaModel.builder()
            .id(655L)
            .name("cover-fallback.png")
            .build();
        File mediaFilePath = File.createTempFile(
            "replace-media-first-part-",
            ".png"
        );
        String json = "{\"id\":655}";
        mediaFilePath.deleteOnExit();

        when(mediaService.getMediaById(655L)).thenReturn(media);
        when(validMediaCondition.test(media)).thenReturn(true);
        when(settingService.getMediaUpDownloaderName()).thenReturn("cloud");
        when(mediaUpDownloaderManager.getMediaUpDownloaderByName("cloud"))
            .thenReturn(mediaUpDownloader);
        when(singletonFactory.getSingletonCast(FileUploader.class))
            .thenReturn(fileUploader);
        when(mediaUpDownloader.isUploadSupported()).thenReturn(false);
        when(settingService.isAllowReduceMediaFileSize()).thenReturn(true);
        when(
            mediaFileService.reduceMediaFileSize(
                MediaType.IMAGE,
                mediaFilePath,
                ZERO_LONG
            )
        )
            .thenReturn(MediaFileSizeReductionResult.NO);
        when(request.getPart("file")).thenReturn(null);
        when(request.getParts()).thenReturn(Collections.singletonList(filePart));
        when(mediaValidator.validateFilePart(filePart, false))
            .thenReturn(fileMetadata);
        when(request.getAsyncContext()).thenReturn(asyncContext);
        when(
            fileSystemManager.getMediaFilePath(
                MediaType.IMAGE.getFolder(),
                "cover-fallback.png"
            )
        ).thenReturn(mediaFilePath);
        when(settingService.getMaxUploadFileSize()).thenReturn(4096L);
        when(mediaService.replaceMedia(any(ReplaceMediaModel.class)))
            .thenReturn(replacedMedia);
        when(objectMapper.writeValueAsString(replacedMedia)).thenReturn(json);
        when(response.getOutputStream()).thenReturn(outputStream);
        doAnswer(answer -> {
            Object[] arguments = answer.getArguments();
            File outputFile = (File) arguments[2];
            EzyExceptionVoid callback = (EzyExceptionVoid) arguments[4];
            Files.write(
                outputFile.toPath(),
                "replacement".getBytes(StandardCharsets.UTF_8)
            );
            callback.apply();
            return null;
        })
            .when(fileUploader)
            .accept(
                same(asyncContext),
                same(filePart),
                same(mediaFilePath),
                eq(4096L),
                any(EzyExceptionVoid.class)
            );

        // when
        instance.replaceMedia(
            request,
            response,
            77L,
            88L,
            655L,
            validMediaCondition
        );

        // then
        ArgumentCaptor<ReplaceMediaModel> replaceMediaCaptor =
            ArgumentCaptor.forClass(ReplaceMediaModel.class);
        ArgumentCaptor<Object> eventCaptor =
            ArgumentCaptor.forClass(Object.class);

        verify(mediaService).getMediaById(655L);
        verify(validMediaCondition).test(media);
        verify(settingService, times(2)).getMediaUpDownloaderName();
        verify(settingService).isAllowReduceMediaFileSize();
        verify(mediaUpDownloaderManager, times(2))
            .getMediaUpDownloaderByName("cloud");
        verify(singletonFactory).getSingletonCast(FileUploader.class);
        verify(mediaUpDownloader).isUploadSupported();
        verify(mediaUpDownloader).isReduceMediaSupported();
        verify(request).getPart("file");
        verify(request).getParts();
        verify(mediaValidator).validateFilePart(filePart, false);
        verify(singletonFactory).getSingletonsOf(MediaTypeResolver.class);
        verify(eventHandlerManager, times(3)).handleEvent(eventCaptor.capture());
        verify(request).getAsyncContext();
        verify(fileSystemManager).getMediaFilePath(
            MediaType.IMAGE.getFolder(),
            "cover-fallback.png"
        );
        verify(settingService).isAllowKeepingReplacedMedia();
        verify(settingService).getMaxUploadFileSize();
        verify(settingService).getMaxDiskUsagePercentage();
        verify(filePart).getSize();
        verify(fileUploader).accept(
            same(asyncContext),
            same(filePart),
            same(mediaFilePath),
            eq(4096L),
            any(EzyExceptionVoid.class)
        );
        verify(mediaFileService).reduceMediaFileSize(
            MediaType.IMAGE,
            mediaFilePath,
            ZERO_LONG
        );
        verify(mediaService).replaceMedia(replaceMediaCaptor.capture());
        verify(objectMapper).writeValueAsString(replacedMedia);
        verify(response).getOutputStream();

        ReplaceMediaModel replaceMediaModel = replaceMediaCaptor.getValue();
        Asserts.assertEquals(replaceMediaModel.getMediaId(), 655L);
        Asserts.assertNull(replaceMediaModel.getOriginalFileName());
        Asserts.assertEquals(replaceMediaModel.getMediaType(), "IMAGE");
        Asserts.assertEquals(replaceMediaModel.getMimeType(), "image/png");
        Asserts.assertEquals(replaceMediaModel.getFileSize(), 11L);

        List<Object> events = eventCaptor.getAllValues();
        Asserts.assertEquals(events.size(), 3);
        Asserts.assertTrue(events.get(0) instanceof MediaUploadEvent);
        Asserts.assertTrue(events.get(1) instanceof MediaFileSizeReductionEvent);
        Asserts.assertTrue(events.get(2) instanceof MediaReplacedEvent);
        Asserts.assertEquals(outputStream.asString(), json);

        verifyNoMoreInteractions(
            request,
            response,
            asyncContext,
            filePart,
            mediaUpDownloader,
            fileUploader,
            validMediaCondition,
            singletonFactory
        );
    }

    @Test
    public void replaceMediaByNameFromRequestTest() throws Exception {
        // given
        HttpServletRequest request = mock(HttpServletRequest.class);
        HttpServletResponse response = mock(HttpServletResponse.class);
        AsyncContext asyncContext = mock(AsyncContext.class);
        Part filePart = mock(Part.class);
        FileUploader fileUploader = mock(FileUploader.class);
        @SuppressWarnings("unchecked")
        Predicate<MediaModel> validMediaCondition = mock(Predicate.class);
        CapturingServletOutputStream outputStream =
            new CapturingServletOutputStream();
        MediaModel currentMedia = MediaModel.builder()
            .id(789L)
            .name("current-media.jpg")
            .uploadFrom("local")
            .type(MediaType.IMAGE)
            .ownerAdminId(55L)
            .ownerUserId(66L)
            .publicMedia(true)
            .build();
        FileMetadata replacementMetadata = FileMetadata.builder()
            .mimeType("image/png")
            .extension("png")
            .mediaType(MediaType.IMAGE)
            .fileSize(444L)
            .build();
        MediaModel replacedMedia = MediaModel.builder()
            .id(789L)
            .name("current-media.jpg")
            .build();
        File mediaFilePath = File.createTempFile("replace-media-by-name-", ".png");
        String json = "{\"id\":789,\"name\":\"current-media.jpg\"}";
        mediaFilePath.deleteOnExit();

        when(mediaService.getMediaByName(55L, 66L, "current-media.jpg"))
            .thenReturn(currentMedia);
        when(validMediaCondition.test(currentMedia)).thenReturn(true);
        when(settingService.getMediaUpDownloaderName()).thenReturn("local");
        when(mediaUpDownloaderManager.getMediaUpDownloaderByName("local"))
            .thenReturn(null);
        when(singletonFactory.getSingletonCast(FileUploader.class))
            .thenReturn(fileUploader);
        when(settingService.isAllowReduceMediaFileSize()).thenReturn(true);
        when(
            mediaFileService.reduceMediaFileSize(
                MediaType.IMAGE,
                mediaFilePath,
                ZERO_LONG
            )
        )
            .thenReturn(MediaFileSizeReductionResult.NO);
        when(request.getPart("file")).thenReturn(filePart);
        when(mediaValidator.validateFilePart(filePart, false))
            .thenReturn(replacementMetadata);
        when(request.getAsyncContext()).thenReturn(asyncContext);
        when(
            fileSystemManager.getMediaFilePath(
                MediaType.IMAGE.getFolder(),
                "current-media.jpg"
            )
        ).thenReturn(mediaFilePath);
        when(settingService.getMaxUploadFileSize()).thenReturn(8192L);
        when(mediaService.replaceMedia(any(ReplaceMediaModel.class)))
            .thenReturn(replacedMedia);
        when(objectMapper.writeValueAsString(replacedMedia)).thenReturn(json);
        when(response.getOutputStream()).thenReturn(outputStream);
        doAnswer(answer -> {
            Object[] arguments = answer.getArguments();
            File outputFile = (File) arguments[2];
            EzyExceptionVoid callback = (EzyExceptionVoid) arguments[4];
            Files.write(
                outputFile.toPath(),
                "replacement-content".getBytes(StandardCharsets.UTF_8)
            );
            callback.apply();
            return null;
        })
            .when(fileUploader)
            .accept(
                same(asyncContext),
                same(filePart),
                same(mediaFilePath),
                eq(8192L),
                any(EzyExceptionVoid.class)
            );

        // when
        instance.replaceMedia(
            request,
            response,
            55L,
            66L,
            "current-media.jpg",
            validMediaCondition
        );

        // then
        ArgumentCaptor<ReplaceMediaModel> replaceMediaCaptor =
            ArgumentCaptor.forClass(ReplaceMediaModel.class);
        ArgumentCaptor<Object> eventCaptor =
            ArgumentCaptor.forClass(Object.class);

        verify(mediaService).getMediaByName(55L, 66L, "current-media.jpg");
        verify(validMediaCondition).test(currentMedia);
        verify(settingService, times(2)).getMediaUpDownloaderName();
        verify(settingService).isAllowReduceMediaFileSize();
        verify(mediaUpDownloaderManager, times(2))
            .getMediaUpDownloaderByName("local");
        verify(singletonFactory).getSingletonCast(FileUploader.class);
        verify(request).getPart("file");
        verify(mediaValidator).validateFilePart(filePart, false);
        verify(singletonFactory).getSingletonsOf(MediaTypeResolver.class);
        verify(eventHandlerManager, times(3)).handleEvent(eventCaptor.capture());
        verify(request).getAsyncContext();
        verify(fileSystemManager).getMediaFilePath(
            MediaType.IMAGE.getFolder(),
            "current-media.jpg"
        );
        verify(settingService).isAllowKeepingReplacedMedia();
        verify(settingService).getMaxUploadFileSize();
        verify(settingService).getMaxDiskUsagePercentage();
        verify(filePart).getSize();
        verify(fileUploader).accept(
            same(asyncContext),
            same(filePart),
            same(mediaFilePath),
            eq(8192L),
            any(EzyExceptionVoid.class)
        );
        verify(mediaFileService).reduceMediaFileSize(
            MediaType.IMAGE,
            mediaFilePath,
            ZERO_LONG
        );
        verify(mediaService).replaceMedia(replaceMediaCaptor.capture());
        verify(objectMapper).writeValueAsString(replacedMedia);
        verify(response).getOutputStream();

        List<Object> events = eventCaptor.getAllValues();
        Asserts.assertEquals(events.size(), 3);
        Asserts.assertTrue(events.get(0) instanceof MediaUploadEvent);
        Asserts.assertTrue(events.get(1) instanceof MediaFileSizeReductionEvent);
        Asserts.assertTrue(events.get(2) instanceof MediaReplacedEvent);

        MediaUploadEvent uploadEvent = (MediaUploadEvent) events.get(0);
        Asserts.assertEquals(uploadEvent.getUploadFrom(), "local");
        Asserts.assertEquals(uploadEvent.getOwnerAdminId(), 55L);
        Asserts.assertEquals(uploadEvent.getOwnerUserId(), 66L);
        Asserts.assertEquals(uploadEvent.getByAdminId(), 55L);
        Asserts.assertEquals(uploadEvent.getByUserId(), 66L);
        Asserts.assertEquals(uploadEvent.getMedia(), currentMedia);
        Asserts.assertEquals(
            uploadEvent.getFileMetadata(),
            replacementMetadata
        );

        ReplaceMediaModel replaceMediaModel = replaceMediaCaptor.getValue();
        Asserts.assertEquals(replaceMediaModel.getMediaId(), 789L);
        Asserts.assertNull(replaceMediaModel.getOriginalFileName());
        Asserts.assertEquals(replaceMediaModel.getMediaType(), "IMAGE");
        Asserts.assertEquals(replaceMediaModel.getMimeType(), "image/png");
        Asserts.assertEquals(replaceMediaModel.getFileSize(), 19L);

        MediaFileSizeReductionEvent reductionEvent =
            (MediaFileSizeReductionEvent) events.get(1);
        Asserts.assertEquals(reductionEvent.getMediaType(), MediaType.IMAGE);
        Asserts.assertEquals(reductionEvent.getMediaFilePath(), mediaFilePath);

        MediaReplacedEvent replacedEvent = (MediaReplacedEvent) events.get(2);
        Asserts.assertEquals(replacedEvent.getByAdminId(), 55L);
        Asserts.assertEquals(replacedEvent.getByUserId(), 66L);
        Asserts.assertEquals(replacedEvent.getMedia(), replacedMedia);
        Asserts.assertEquals(replacedEvent.getMediaFilePath(), mediaFilePath);
        Asserts.assertEquals(outputStream.asString(), json);

        verifyNoMoreInteractions(
            request,
            response,
            asyncContext,
            filePart,
            fileUploader,
            validMediaCondition,
            singletonFactory
        );
    }

    @Test
    public void reduceMediaFileSizeWhenNotAllowTest() throws Exception {
        // given
        File mediaFilePath = File.createTempFile(
            "reduce-media-disabled-",
            ".png"
        );
        mediaFilePath.deleteOnExit();
        when(settingService.isAllowReduceMediaFileSize()).thenReturn(false);

        // when
        MediaFileSizeReductionResult actual = instance.reduceMediaFileSize(
            1L,
            2L,
            MediaType.IMAGE,
            mediaFilePath
        );

        // then
        Asserts.assertTrue(!actual.isReduced());
        Asserts.assertEquals(actual.getOriginalSizeFileName(), null);
        Asserts.assertEquals(actual.getNewFileMimeType(), null);
        Asserts.assertEquals(actual.getNewFileSize(), 0L);
        verify(settingService).isAllowReduceMediaFileSize();
    }

    @Test
    public void reduceMediaFileSizeUseMediaUpDownloaderWhenSupportedTest()
        throws Exception {
        // given
        File mediaFilePath = File.createTempFile(
            "reduce-media-cloud-",
            ".png"
        );
        MediaUpDownloader mediaUpDownloader = mock(MediaUpDownloader.class);
        MediaFileSizeReductionResult reductionResult =
            MediaFileSizeReductionResult.builder()
                .reduced(true)
                .originalSizeFileName("original_logo.png")
                .newFileName("logo-reduced.png")
                .newFileMimeType("image/jpeg")
                .newFileSize(123L)
                .build();
        mediaFilePath.deleteOnExit();

        when(settingService.isAllowReduceMediaFileSize()).thenReturn(true);
        when(settingService.getMediaUpDownloaderName()).thenReturn("cloud");
        when(mediaUpDownloaderManager.getMediaUpDownloaderByName("cloud"))
            .thenReturn(mediaUpDownloader);
        when(mediaUpDownloader.isReduceMediaSupported()).thenReturn(true);
        when(
            mediaUpDownloader.reduceMediaFileSize(
                eq(1L),
                eq(2L),
                any(MediaFileSizeReductionArguments.class)
            )
        )
            .thenReturn(reductionResult);

        // when
        MediaFileSizeReductionResult actual = instance.reduceMediaFileSize(
            1L,
            2L,
            MediaType.IMAGE,
            mediaFilePath
        );

        // then
        ArgumentCaptor<MediaFileSizeReductionArguments> argumentsCaptor =
            ArgumentCaptor.forClass(MediaFileSizeReductionArguments.class);

        Asserts.assertEquals(actual, reductionResult);
        verify(settingService).isAllowReduceMediaFileSize();
        verify(settingService).getMediaUpDownloaderName();
        verify(mediaUpDownloaderManager).getMediaUpDownloaderByName("cloud");
        verify(mediaUpDownloader).isReduceMediaSupported();
        verify(mediaUpDownloader).reduceMediaFileSize(
            eq(1L),
            eq(2L),
            argumentsCaptor.capture()
        );

        MediaFileSizeReductionArguments arguments =
            argumentsCaptor.getValue();
        Asserts.assertNull(arguments.getMedia());
        Asserts.assertEquals(arguments.getMediaType(), MediaType.IMAGE);
        Asserts.assertEquals(arguments.getMediaFilePath(), mediaFilePath);

        verifyNoMoreInteractions(mediaUpDownloader);
    }

    @Test
    public void reduceMediaFileSizeByIdWhenFileStoredByMediaUpDownloaderTest() {
        // given: the media file is stored by a plugin (e.g. S3), not on
        // the local disk
        @SuppressWarnings("unchecked")
        Predicate<MediaModel> validMediaCondition = mock(Predicate.class);
        MediaUpDownloader mediaUpDownloader = mock(MediaUpDownloader.class);
        File notExistedFilePath = new File(
            "not-existed-folder/cloud-media.png"
        );
        MediaModel media = MediaModel.builder()
            .id(124L)
            .name("cloud-media.png")
            .type(MediaType.IMAGE)
            .mimeType("image/png")
            .fileSize(2048L)
            .build();
        when(mediaService.getMediaById(124L)).thenReturn(media);
        when(validMediaCondition.test(media)).thenReturn(true);
        when(
            fileSystemManager.getMediaFilePath(
                MediaType.IMAGE.getFolder(),
                "cloud-media.png"
            )
        ).thenReturn(notExistedFilePath);
        when(settingService.isAllowReduceMediaFileSize()).thenReturn(true);
        when(settingService.getMediaUpDownloaderName()).thenReturn("cloud");
        when(mediaUpDownloaderManager.getMediaUpDownloaderByName("cloud"))
            .thenReturn(mediaUpDownloader);
        when(mediaUpDownloader.isReduceMediaSupported()).thenReturn(true);
        when(
            mediaUpDownloader.reduceMediaFileSize(
                eq(1L),
                eq(2L),
                any(MediaFileSizeReductionArguments.class)
            )
        ).thenReturn(MediaFileSizeReductionResult.NO);
        when(mediaService.replaceMedia(any(ReplaceMediaModel.class)))
            .thenReturn(media);

        // when
        instance.reduceMediaFileSizeById(
            1L,
            2L,
            124L,
            512L,
            validMediaCondition
        );

        // then: the plugin knows which media it must reduce and the stored
        // file size is kept instead of being reset to 0
        ArgumentCaptor<MediaFileSizeReductionArguments> argumentsCaptor =
            ArgumentCaptor.forClass(MediaFileSizeReductionArguments.class);
        ArgumentCaptor<ReplaceMediaModel> replaceMediaCaptor =
            ArgumentCaptor.forClass(ReplaceMediaModel.class);
        verify(mediaUpDownloader).reduceMediaFileSize(
            eq(1L),
            eq(2L),
            argumentsCaptor.capture()
        );
        verify(mediaService).replaceMedia(replaceMediaCaptor.capture());
        verify(mediaService).getMediaById(124L);
        verify(fileSystemManager).getMediaFilePath(
            MediaType.IMAGE.getFolder(),
            "cloud-media.png"
        );
        verify(settingService).isAllowReduceMediaFileSize();
        verify(settingService).getMediaUpDownloaderName();
        verify(mediaUpDownloaderManager).getMediaUpDownloaderByName("cloud");
        verify(eventHandlerManager).handleEvent(
            any(MediaFileSizeReducedEvent.class)
        );

        MediaFileSizeReductionArguments arguments =
            argumentsCaptor.getValue();
        Asserts.assertEquals(arguments.getMedia(), media);
        Asserts.assertEquals(arguments.getMediaType(), MediaType.IMAGE);
        Asserts.assertEquals(arguments.getExpectedFileSize(), 512L);
        Asserts.assertEquals(replaceMediaCaptor.getValue().getFileSize(), 2048L);
    }

    @Test
    public void reduceMediaFileSizeByIdTest() throws Exception {
        // given
        @SuppressWarnings("unchecked")
        Predicate<MediaModel> validMediaCondition = mock(Predicate.class);
        File mediaFilePath = File.createTempFile(
            "reduce-media-by-id-",
            ".png"
        );
        MediaModel media = MediaModel.builder()
            .id(123L)
            .name("avatar.png")
            .originalName("avatar-source.png")
            .type(MediaType.IMAGE)
            .mimeType("image/png")
            .build();
        MediaModel replacedMedia = MediaModel.builder()
            .id(123L)
            .name("avatar-reduced.png")
            .build();
        MediaFileSizeReductionResult reductionResult =
            MediaFileSizeReductionResult.builder()
                .reduced(true)
                .originalSizeFileName("avatar-original.png")
                .newFileName("avatar-reduced.png")
                .newFileMimeType("image/jpeg")
                .newFileSize(456L)
                .build();
        mediaFilePath.deleteOnExit();

        when(mediaService.getMediaById(123L)).thenReturn(media);
        when(validMediaCondition.test(media)).thenReturn(true);
        when(
            fileSystemManager.getMediaFilePath(
                MediaType.IMAGE.getFolder(),
                "avatar.png"
            )
        ).thenReturn(mediaFilePath);
        when(settingService.isAllowReduceMediaFileSize()).thenReturn(true);
        when(settingService.getMediaUpDownloaderName()).thenReturn("cloud");
        when(mediaUpDownloaderManager.getMediaUpDownloaderByName("cloud"))
            .thenReturn(null);
        when(
            eventHandlerManager.handleEvent(
                any(MediaFileSizeReductionEvent.class)
            )
        ).thenReturn(reductionResult);
        when(mediaService.replaceMedia(any(ReplaceMediaModel.class)))
            .thenReturn(replacedMedia);

        // when
        MediaFileSizeReductionResult actual = instance.reduceMediaFileSizeById(
            1L,
            2L,
            123L,
            789L,
            validMediaCondition
        );

        // then
        ArgumentCaptor<Object> eventCaptor =
            ArgumentCaptor.forClass(Object.class);
        ArgumentCaptor<ReplaceMediaModel> replaceMediaCaptor =
            ArgumentCaptor.forClass(ReplaceMediaModel.class);

        Asserts.assertEquals(actual, reductionResult);
        verify(mediaService).getMediaById(123L);
        verify(validMediaCondition).test(media);
        verify(fileSystemManager).getMediaFilePath(
            MediaType.IMAGE.getFolder(),
            "avatar.png"
        );
        verify(settingService).isAllowReduceMediaFileSize();
        verify(settingService).getMediaUpDownloaderName();
        verify(mediaUpDownloaderManager).getMediaUpDownloaderByName("cloud");
        verify(eventHandlerManager, times(2)).handleEvent(eventCaptor.capture());
        verify(mediaService).replaceMedia(replaceMediaCaptor.capture());
        verify(mediaService).saveMediaOriginalSizeFileNameIfNotExists(
            123L,
            "avatar-original.png"
        );
        verify(mediaService).saveMediaSlugIfNotExists(
            123L,
            "avatar-original.png"
        );
        verify(mediaService).saveMediaSlugIfNotExists(123L, "avatar.png");
        List<Object> events = eventCaptor.getAllValues();
        Asserts.assertEquals(events.size(), 2);
        Asserts.assertTrue(events.get(0) instanceof MediaFileSizeReductionEvent);
        Asserts.assertTrue(events.get(1) instanceof MediaFileSizeReducedEvent);

        MediaFileSizeReductionEvent event =
            (MediaFileSizeReductionEvent) events.get(0);
        Asserts.assertEquals(event.getMediaType(), MediaType.IMAGE);
        Asserts.assertEquals(event.getMediaFilePath(), mediaFilePath);
        Asserts.assertEquals(event.getExpectedFileSize(), 789L);

        ReplaceMediaModel replaceMediaModel = replaceMediaCaptor.getValue();
        Asserts.assertEquals(replaceMediaModel.getMediaId(), 123L);
        Asserts.assertEquals(replaceMediaModel.getFileName(), "avatar-reduced.png");
        Asserts.assertEquals(
            replaceMediaModel.getOriginalFileName(),
            "avatar-source.png"
        );
        Asserts.assertEquals(replaceMediaModel.getMediaType(), media.getTypeText());
        Asserts.assertEquals(replaceMediaModel.getMimeType(), "image/jpeg");
        Asserts.assertEquals(replaceMediaModel.getFileSize(), 456L);

        MediaFileSizeReducedEvent reducedEvent =
            (MediaFileSizeReducedEvent) events.get(1);
        Asserts.assertEquals(reducedEvent.getByAdminId(), 1L);
        Asserts.assertEquals(reducedEvent.getByUserId(), 2L);
        Asserts.assertEquals(reducedEvent.getMedia(), replacedMedia);
        Asserts.assertEquals(
            reducedEvent.getMediaFilePath(),
            new File(mediaFilePath.getParentFile(), "avatar-reduced.png")
        );

        verifyNoMoreInteractions(validMediaCondition);
    }

    @Test
    public void reduceMediaFileSizeByIdMediaNotFoundTest() {
        // given
        @SuppressWarnings("unchecked")
        Predicate<MediaModel> validMediaCondition = mock(Predicate.class);

        when(mediaService.getMediaById(123L)).thenReturn(null);

        // when
        Throwable e = Asserts.assertThrows(() ->
            instance.reduceMediaFileSizeById(
                1L,
                2L,
                123L,
                789L,
                validMediaCondition
            )
        );

        // then
        Asserts.assertEqualsType(e, MediaNotFoundException.class);
        verify(mediaService).getMediaById(123L);

        verifyNoMoreInteractions(validMediaCondition);
    }

    @Test
    public void reduceMediaFileSizeByNameTest() throws Exception {
        // given
        @SuppressWarnings("unchecked")
        Predicate<MediaModel> validMediaCondition = mock(Predicate.class);
        File mediaFilePath = File.createTempFile(
            "reduce-media-by-name-",
            ".mp4"
        );
        MediaModel media = MediaModel.builder()
            .id(456L)
            .name("intro.mp4")
            .originalName("intro-source.mp4")
            .type(MediaType.VIDEO)
            .mimeType("video/mp4")
            .build();
        MediaModel replacedMedia = MediaModel.builder()
            .id(456L)
            .name("intro-reduced.mp4")
            .build();
        MediaFileSizeReductionResult reductionResult =
            MediaFileSizeReductionResult.builder()
                .reduced(true)
                .originalSizeFileName("intro-original.mp4")
                .newFileName("intro-reduced.mp4")
                .newFileMimeType("video/mp4")
                .newFileSize(1024L)
                .build();
        mediaFilePath.deleteOnExit();

        when(mediaService.getMediaByName(1L, 2L, "intro.mp4")).thenReturn(media);
        when(validMediaCondition.test(media)).thenReturn(true);
        when(
            fileSystemManager.getMediaFilePath(
                MediaType.VIDEO.getFolder(),
                "intro.mp4"
            )
        ).thenReturn(mediaFilePath);
        when(settingService.isAllowReduceMediaFileSize()).thenReturn(true);
        when(settingService.getMediaUpDownloaderName()).thenReturn("cloud");
        when(mediaUpDownloaderManager.getMediaUpDownloaderByName("cloud"))
            .thenReturn(null);
        when(
            eventHandlerManager.handleEvent(
                any(MediaFileSizeReductionEvent.class)
            )
        ).thenReturn(reductionResult);
        when(mediaService.replaceMedia(any(ReplaceMediaModel.class)))
            .thenReturn(replacedMedia);

        // when
        MediaFileSizeReductionResult actual =
            instance.reduceMediaFileSizeByName(
                1L,
                2L,
                "intro.mp4",
                2048L,
                validMediaCondition
            );

        // then
        ArgumentCaptor<Object> eventCaptor =
            ArgumentCaptor.forClass(Object.class);
        ArgumentCaptor<ReplaceMediaModel> replaceMediaCaptor =
            ArgumentCaptor.forClass(ReplaceMediaModel.class);

        Asserts.assertEquals(actual, reductionResult);
        verify(mediaService).getMediaByName(1L, 2L, "intro.mp4");
        verify(validMediaCondition).test(media);
        verify(fileSystemManager).getMediaFilePath(
            MediaType.VIDEO.getFolder(),
            "intro.mp4"
        );
        verify(settingService).isAllowReduceMediaFileSize();
        verify(settingService).getMediaUpDownloaderName();
        verify(mediaUpDownloaderManager).getMediaUpDownloaderByName("cloud");
        verify(eventHandlerManager, times(2)).handleEvent(eventCaptor.capture());
        verify(mediaService).replaceMedia(replaceMediaCaptor.capture());
        verify(mediaService).saveMediaOriginalSizeFileNameIfNotExists(
            456L,
            "intro-original.mp4"
        );
        verify(mediaService).saveMediaSlugIfNotExists(
            456L,
            "intro-original.mp4"
        );
        verify(mediaService).saveMediaSlugIfNotExists(456L, "intro.mp4");
        List<Object> events = eventCaptor.getAllValues();
        Asserts.assertEquals(events.size(), 2);
        Asserts.assertTrue(events.get(0) instanceof MediaFileSizeReductionEvent);
        Asserts.assertTrue(events.get(1) instanceof MediaFileSizeReducedEvent);

        MediaFileSizeReductionEvent event =
            (MediaFileSizeReductionEvent) events.get(0);
        Asserts.assertEquals(event.getMediaType(), MediaType.VIDEO);
        Asserts.assertEquals(event.getMediaFilePath(), mediaFilePath);
        Asserts.assertEquals(event.getExpectedFileSize(), 2048L);

        ReplaceMediaModel replaceMediaModel = replaceMediaCaptor.getValue();
        Asserts.assertEquals(replaceMediaModel.getMediaId(), 456L);
        Asserts.assertEquals(replaceMediaModel.getFileName(), "intro-reduced.mp4");
        Asserts.assertEquals(
            replaceMediaModel.getOriginalFileName(),
            "intro-source.mp4"
        );
        Asserts.assertEquals(replaceMediaModel.getMediaType(), media.getTypeText());
        Asserts.assertEquals(replaceMediaModel.getMimeType(), "video/mp4");
        Asserts.assertEquals(replaceMediaModel.getFileSize(), 1024L);

        MediaFileSizeReducedEvent reducedEvent =
            (MediaFileSizeReducedEvent) events.get(1);
        Asserts.assertEquals(reducedEvent.getByAdminId(), 1L);
        Asserts.assertEquals(reducedEvent.getByUserId(), 2L);
        Asserts.assertEquals(reducedEvent.getMedia(), replacedMedia);
        Asserts.assertEquals(
            reducedEvent.getMediaFilePath(),
            new File(mediaFilePath.getParentFile(), "intro-reduced.mp4")
        );

        verifyNoMoreInteractions(validMediaCondition);
    }

    @Test
    public void reduceMediaFileSizeByNameMediaInvalidTest() {
        // given
        @SuppressWarnings("unchecked")
        Predicate<MediaModel> validMediaCondition = mock(Predicate.class);
        MediaModel media = MediaModel.builder()
            .id(456L)
            .name("intro.mp4")
            .type(MediaType.VIDEO)
            .build();

        when(mediaService.getMediaByName(1L, 2L, "intro.mp4")).thenReturn(media);
        when(validMediaCondition.test(media)).thenReturn(false);

        // when
        Throwable e = Asserts.assertThrows(() ->
            instance.reduceMediaFileSizeByName(
                1L,
                2L,
                "intro.mp4",
                2048L,
                validMediaCondition
            )
        );

        // then
        Asserts.assertEqualsType(e, MediaNotFoundException.class);
        verify(mediaService).getMediaByName(1L, 2L, "intro.mp4");
        verify(validMediaCondition).test(media);

        verifyNoMoreInteractions(validMediaCondition);
    }

    @Test
    public void saveMediaFileSizeReductionResultWhenReducedTest() {
        // given
        MediaFileSizeReductionResult reductionResult =
            MediaFileSizeReductionResult.builder()
                .reduced(true)
                .originalSizeFileName("original_logo.png")
                .newFileName("logo-reduced.png")
                .newFileMimeType("image/jpeg")
                .newFileSize(123L)
                .build();

        // when
        instance.saveMediaFileSizeReductionResult(
            678L,
            reductionResult,
            "logo.png"
        );

        // then
        verify(mediaService).saveMediaOriginalSizeFileNameIfNotExists(
            678L,
            "original_logo.png"
        );
        verify(mediaService).saveMediaSlugIfNotExists(
            678L,
            "original_logo.png"
        );
        verify(mediaService).saveMediaSlugIfNotExists(678L, "logo.png");
    }

    @Test
    public void saveMediaFileWhenUrlInvalidTest() throws Exception {
        // given
        MediaUpDownloader mediaUpDownloader = mock(MediaUpDownloader.class);
        String mediaUrl = "http://not-found.invalid/images/logo.png";

        // when
        long actual = instance.saveMediaFile(
            MediaType.IMAGE,
            mediaUrl,
            UploadFrom.ADMIN,
            101L,
            202L
        );

        // then
        Asserts.assertEquals(actual, 0L);
        verifyNoMoreInteractions(
            settingService,
            mediaUpDownloaderManager,
            mediaUpDownloader,
            fileSystemManager,
            mediaService,
            httpClient,
            mediaFileService,
            eventHandlerManager
        );
    }

    @Test
    public void saveMediaFileFromInternalUrlTest() {
        // given
        String mediaUrl = "https://127.0.0.1/banner.png";

        // when
        long actual = instance.saveMediaFile(
            MediaType.IMAGE,
            mediaUrl,
            UploadFrom.ADMIN,
            101L,
            202L
        );

        // then
        Asserts.assertEquals(actual, 0L);
        verifyNoMoreInteractions(
            settingService,
            mediaUpDownloaderManager,
            fileSystemManager,
            mediaService,
            httpClient
        );
    }

    @Test
    public void saveMediaFileFromInternalUrlOrThrowTest() {
        // given
        String mediaUrl = "https://127.0.0.1/banner.png";

        // when
        Throwable e = Asserts.assertThrows(() ->
            instance.saveMediaFileFromUrlOrThrow(
                "ADMIN",
                101L,
                202L,
                SaveMediaFileFromUrlModel.builder()
                    .mediaType(MediaType.IMAGE.toString())
                    .mediaUrl(mediaUrl)
                    .build()
            )
        );

        // then
        Asserts.assertEqualsType(e, HttpBadRequestException.class);
        verifyNoMoreInteractions(
            settingService,
            mediaUpDownloaderManager,
            fileSystemManager,
            mediaService,
            httpClient
        );
    }

    @Test
    public void saveMediaFileFromUrlOrThrowWithValidUrlTest()
        throws Exception {
        // given
        String mediaUrl = "https://ezyplatform.com/images/logo.png";
        cachePublicAddressForHost("ezyplatform.com");
        File mediaFolder = Files.createTempDirectory(
            "save-media-from-url-"
        ).toFile();
        mediaFolder.deleteOnExit();
        File mediaFile = new File(mediaFolder, "stored-logo.png");
        mediaFile.deleteOnExit();
        Files.write(mediaFile.toPath(), pngFileBytes());
        MediaModel media = MediaModel.builder()
            .id(345L)
            .name("stored-logo.png")
            .build();

        when(settingService.getMediaUpDownloaderName()).thenReturn("local");
        when(mediaUpDownloaderManager.getMediaUpDownloaderByName("local"))
            .thenReturn(null);
        when(fileSystemManager.getMediaFolderPath(MediaType.IMAGE.getFolder()))
            .thenReturn(mediaFolder);
        when(mediaService.generateMediaFileName(mediaUrl, "png"))
            .thenReturn("stored-logo.png");
        when(
            httpClient.download(
                mediaUrl,
                mediaFolder,
                "stored-logo.png"
            )
        )
            .thenReturn(
                new DownloadFileResult("logo.png", "stored-logo.png")
            );
        when(settingService.isAllowReduceMediaFileSize()).thenReturn(false);
        when(mediaService.addMedia(eq("ADMIN"), any(AddMediaModel.class)))
            .thenReturn(media);

        // when
        long actual = instance.saveMediaFileFromUrlOrThrow(
            "ADMIN",
            101L,
            202L,
            SaveMediaFileFromUrlModel.builder()
                .mediaType(MediaType.IMAGE.toString())
                .mediaUrl(mediaUrl)
                .build()
        );

        // then
        ArgumentCaptor<AddMediaModel> addMediaCaptor =
            ArgumentCaptor.forClass(AddMediaModel.class);
        ArgumentCaptor<Object> eventCaptor =
            ArgumentCaptor.forClass(Object.class);

        Asserts.assertEquals(actual, 345L);
        verify(settingService).getMediaUpDownloaderName();
        verify(mediaUpDownloaderManager).getMediaUpDownloaderByName("local");
        verify(fileSystemManager).getMediaFolderPath(MediaType.IMAGE.getFolder());
        verify(mediaService).generateMediaFileName(mediaUrl, "png");
        verify(settingService, times(2)).getMaxDiskUsagePercentage();
        verify(httpClient).download(
            mediaUrl,
            mediaFolder,
            "stored-logo.png"
        );
        verify(settingService).isAllowReduceMediaFileSize();
        verify(mediaService).containsMedia("logo.png");
        verify(mediaService).addMedia(
            eq("ADMIN"),
            addMediaCaptor.capture()
        );
        verify(eventHandlerManager, times(2)).handleEvent(eventCaptor.capture());
        InOrder inOrder = inOrder(eventHandlerManager, httpClient);
        inOrder.verify(eventHandlerManager).handleEvent(isA(MediaUploadEvent.class));
        inOrder.verify(httpClient).download(
            mediaUrl,
            mediaFolder,
            "stored-logo.png"
        );
        inOrder.verify(eventHandlerManager).handleEvent(
            isA(MediaUploadedEvent.class)
        );

        AddMediaModel addMediaModel = addMediaCaptor.getValue();
        Asserts.assertEquals(addMediaModel.getFileName(), "stored-logo.png");
        Asserts.assertEquals(addMediaModel.getOriginalFileName(), "logo.png");
        Asserts.assertEquals(addMediaModel.getMediaType(), "IMAGE");
        Asserts.assertEquals(addMediaModel.getMimeType(), "image/png");
        Asserts.assertEquals(addMediaModel.getFileSize(), mediaFile.length());
        Asserts.assertEquals(addMediaModel.getOwnerAdminId(), 101L);
        Asserts.assertEquals(addMediaModel.getOwnerUserId(), 202L);
        Asserts.assertFalse(addMediaModel.isNotPublic());

        List<Object> events = eventCaptor.getAllValues();
        Asserts.assertEqualsType(events.get(0), MediaUploadEvent.class);
        MediaUploadEvent uploadEvent = (MediaUploadEvent) events.get(0);
        Asserts.assertEquals(uploadEvent.getByAdminId(), 101L);
        Asserts.assertEquals(uploadEvent.getByUserId(), 202L);
        Asserts.assertEquals(uploadEvent.getUploadFrom(), "ADMIN");
        Asserts.assertEquals(uploadEvent.getOwnerAdminId(), 101L);
        Asserts.assertEquals(uploadEvent.getOwnerUserId(), 202L);
        Asserts.assertEquals(uploadEvent.getMediaUrl(), mediaUrl);
        Asserts.assertEquals(
            uploadEvent.getFileMetadata().getMediaType(),
            MediaType.IMAGE
        );
        Asserts.assertEquals(
            uploadEvent.getFileMetadata().getMediaTypeText(),
            "IMAGE"
        );
        Asserts.assertEquals(
            uploadEvent.getFileMetadata().getExtension(),
            "png"
        );

        Asserts.assertEqualsType(events.get(1), MediaUploadedEvent.class);
        MediaUploadedEvent event = (MediaUploadedEvent) events.get(1);
        Asserts.assertEquals(event.getByAdminId(), 101L);
        Asserts.assertEquals(event.getByUserId(), 202L);
        Asserts.assertEquals(event.getMedia(), media);
        Asserts.assertEquals(event.getMediaFilePath(), mediaFile);
    }

    @Test
    public void saveMediaFileFromUrlOrThrowUseMediaUpDownloaderWhenSupportedTest()
        throws Exception {
        // given
        String mediaUrl = "https://ezyplatform.com/images/logo.png";
        cachePublicAddressForHost("ezyplatform.com");
        MediaUpDownloader mediaUpDownloader = mock(MediaUpDownloader.class);
        when(settingService.getMediaUpDownloaderName()).thenReturn("cloud");
        when(mediaUpDownloaderManager.getMediaUpDownloaderByName("cloud"))
            .thenReturn(mediaUpDownloader);
        when(mediaUpDownloader.isUploadFromUrlSupported()).thenReturn(true);
        when(
            mediaUpDownloader.uploadFromUrl(
                any(MediaUploadFromUrlArguments.class)
            )
        )
            .thenReturn(456L);

        // when
        long actual = instance.saveMediaFileFromUrlOrThrow(
            "ADMIN",
            101L,
            202L,
            SaveMediaFileFromUrlModel.builder()
                .mediaType(MediaType.IMAGE.toString())
                .mediaUrl(mediaUrl)
                .notPublic(true)
                .build()
        );

        // then
        ArgumentCaptor<MediaUploadFromUrlArguments> argumentsCaptor =
            ArgumentCaptor.forClass(MediaUploadFromUrlArguments.class);

        Asserts.assertEquals(actual, 456L);
        verify(settingService).getMediaUpDownloaderName();
        verify(mediaUpDownloaderManager).getMediaUpDownloaderByName("cloud");
        verify(mediaUpDownloader).isUploadFromUrlSupported();
        verify(mediaUpDownloader).uploadFromUrl(argumentsCaptor.capture());

        MediaUploadFromUrlArguments arguments = argumentsCaptor.getValue();
        Asserts.assertTrue(arguments.getTika() != null);
        Asserts.assertEquals(arguments.getHttpClient(), httpClient);
        Asserts.assertEquals(arguments.getUploadFrom(), "ADMIN");
        Asserts.assertEquals(arguments.getAction(), UploadAction.ADD);
        Asserts.assertEquals(arguments.getMediaType(), "IMAGE");
        Asserts.assertEquals(arguments.getMediaUrl(), mediaUrl);
        Asserts.assertEquals(arguments.getOwnerAdminId(), 101L);
        Asserts.assertEquals(arguments.getOwnerUserId(), 202L);
        Asserts.assertEquals(arguments.getByAdminId(), 101L);
        Asserts.assertEquals(arguments.getByUserId(), 202L);
        Asserts.assertTrue(arguments.isNotPublic());

        ArgumentCaptor<MediaUploadEvent> eventCaptor =
            ArgumentCaptor.forClass(MediaUploadEvent.class);
        InOrder inOrder = inOrder(eventHandlerManager, mediaUpDownloader);
        inOrder.verify(eventHandlerManager).handleEvent(eventCaptor.capture());
        inOrder.verify(mediaUpDownloader).uploadFromUrl(
            any(MediaUploadFromUrlArguments.class)
        );
        MediaUploadEvent uploadEvent = eventCaptor.getValue();
        Asserts.assertEquals(uploadEvent.getByAdminId(), 101L);
        Asserts.assertEquals(uploadEvent.getByUserId(), 202L);
        Asserts.assertEquals(uploadEvent.getUploadFrom(), "ADMIN");
        Asserts.assertEquals(uploadEvent.getOwnerAdminId(), 101L);
        Asserts.assertEquals(uploadEvent.getOwnerUserId(), 202L);
        Asserts.assertEquals(uploadEvent.getMediaUrl(), mediaUrl);
        Asserts.assertEquals(
            uploadEvent.getFileMetadata().getMediaType(),
            MediaType.IMAGE
        );
        Asserts.assertEquals(
            uploadEvent.getFileMetadata().getExtension(),
            "png"
        );

        verifyNoMoreInteractions(mediaUpDownloader);
    }

    @Test
    public void saveMediaFileFromUrlOrThrowWhenUploadEventRejectedTest()
        throws Exception {
        // given
        String mediaUrl = "https://ezyplatform.com/images/logo.png";
        cachePublicAddressForHost("ezyplatform.com");
        IllegalStateException rejected =
            new IllegalStateException("media limit reached");
        when(eventHandlerManager.handleEvent(isA(MediaUploadEvent.class)))
            .thenThrow(rejected);

        // when
        Throwable e = Asserts.assertThrows(() ->
            instance.saveMediaFileFromUrlOrThrow(
                "USER",
                0L,
                202L,
                SaveMediaFileFromUrlModel.builder()
                    .mediaType(MediaType.IMAGE.toString())
                    .mediaUrl(mediaUrl)
                    .build()
            )
        );

        // then
        Asserts.assertEquals(e, rejected);
        verify(eventHandlerManager).handleEvent(isA(MediaUploadEvent.class));
        verifyNoMoreInteractions(
            settingService,
            mediaUpDownloaderManager,
            fileSystemManager,
            mediaService,
            httpClient
        );
    }

    @Test
    public void updateMediaIdTest() throws Exception {
        // given
        @SuppressWarnings("unchecked")
        Predicate<MediaModel> validMediaCondition = mock(Predicate.class);
        UpdateMediaRequest request = new UpdateMediaRequest();
        request.setTitle("new title");
        MediaModel media = MediaModel.builder()
            .id(789L)
            .name("poster.png")
            .type(MediaType.IMAGE)
            .build();
        MediaModel updatedMedia = MediaModel.builder()
            .id(789L)
            .name("poster.png")
            .title("new title")
            .build();
        UpdateMediaModel updateMediaModel = UpdateMediaModel.builder()
            .title("new title")
            .fileSize(12L)
            .build();
        File mediaFilePath = File.createTempFile("update-media-", ".png");
        mediaFilePath.deleteOnExit();
        Files.write(
            mediaFilePath.toPath(),
            "hello world!".getBytes(StandardCharsets.UTF_8)
        );

        when(mediaValidator.validateMediaId(789L)).thenReturn(media);
        when(validMediaCondition.test(media)).thenReturn(true);
        when(
            fileSystemManager.getMediaFilePath(
                MediaType.IMAGE.getFolder(),
                "poster.png"
            )
        ).thenReturn(mediaFilePath);
        when(requestToModelConverter.toModel(request))
            .thenReturn(updateMediaModel);
        when(mediaService.updateMedia(789L, updateMediaModel))
            .thenReturn(updatedMedia);

        // when
        instance.updateMedia(
            11L,
            22L,
            789L,
            request,
            validMediaCondition
        );

        // then
        ArgumentCaptor<MediaUpdatedEvent> eventCaptor =
            ArgumentCaptor.forClass(MediaUpdatedEvent.class);

        verify(mediaValidator).validate(789L, request);
        verify(mediaValidator).validateMediaId(789L);
        verify(validMediaCondition).test(media);
        verify(fileSystemManager).getMediaFilePath(
            MediaType.IMAGE.getFolder(),
            "poster.png"
        );
        verify(requestToModelConverter).toModel(request);
        verify(mediaService).updateMedia(789L, updateMediaModel);
        verify(eventHandlerManager).handleEvent(eventCaptor.capture());

        Asserts.assertEquals(request.getFileSize(), mediaFilePath.length());
        Asserts.assertEquals(eventCaptor.getValue().getMedia(), updatedMedia);
        Asserts.assertEquals(eventCaptor.getValue().getByAdminId(), 11L);
        Asserts.assertEquals(eventCaptor.getValue().getByUserId(), 22L);

        InOrder inOrder = inOrder(
            mediaValidator,
            validMediaCondition,
            fileSystemManager,
            requestToModelConverter,
            mediaService,
            eventHandlerManager
        );
        inOrder.verify(mediaValidator).validate(789L, request);
        inOrder.verify(mediaValidator).validateMediaId(789L);
        inOrder.verify(validMediaCondition).test(media);
        inOrder.verify(fileSystemManager).getMediaFilePath(
            MediaType.IMAGE.getFolder(),
            "poster.png"
        );
        inOrder.verify(requestToModelConverter).toModel(request);
        inOrder.verify(mediaService).updateMedia(789L, updateMediaModel);
        inOrder.verify(eventHandlerManager).handleEvent(any(MediaUpdatedEvent.class));

        verifyNoMoreInteractions(validMediaCondition);
    }

    @Test
    public void updateMediaIdIncludeUrlRequestTest() throws Exception {
        // given
        @SuppressWarnings("unchecked")
        Predicate<MediaModel> validMediaCondition = mock(Predicate.class);
        UpdateMediaIncludeUrlRequest request =
            new UpdateMediaIncludeUrlRequest();
        request.setTitle("updated title");
        request.setUrl("https://cdn.example.com/updated.mp4");
        MediaModel media = MediaModel.builder()
            .id(790L)
            .name("video.mp4")
            .type(MediaType.VIDEO)
            .build();
        MediaModel updatedMedia = MediaModel.builder()
            .id(790L)
            .name("video.mp4")
            .title("updated title")
            .build();
        UpdateMediaModel updateMediaModel = UpdateMediaModel.builder()
            .title("updated title")
            .url("https://cdn.example.com/updated.mp4")
            .fileSize(13L)
            .build();
        File mediaFilePath = File.createTempFile("update-media-url-", ".mp4");
        mediaFilePath.deleteOnExit();
        Files.write(
            mediaFilePath.toPath(),
            "hello world!!".getBytes(StandardCharsets.UTF_8)
        );

        when(mediaValidator.validateMediaId(790L)).thenReturn(media);
        when(validMediaCondition.test(media)).thenReturn(true);
        when(
            fileSystemManager.getMediaFilePath(
                MediaType.VIDEO.getFolder(),
                "video.mp4"
            )
        ).thenReturn(mediaFilePath);
        when(requestToModelConverter.toModel(request))
            .thenReturn(updateMediaModel);
        when(mediaService.updateMedia(790L, updateMediaModel))
            .thenReturn(updatedMedia);

        // when
        instance.updateMedia(
            11L,
            22L,
            790L,
            request,
            validMediaCondition
        );

        // then
        ArgumentCaptor<MediaUpdatedEvent> eventCaptor =
            ArgumentCaptor.forClass(MediaUpdatedEvent.class);

        verify(mediaValidator).validate(790L, request);
        verify(mediaValidator).validateMediaId(790L);
        verify(validMediaCondition).test(media);
        verify(fileSystemManager).getMediaFilePath(
            MediaType.VIDEO.getFolder(),
            "video.mp4"
        );
        verify(requestToModelConverter).toModel(request);
        verify(mediaService).updateMedia(790L, updateMediaModel);
        verify(eventHandlerManager).handleEvent(eventCaptor.capture());

        Asserts.assertEquals(request.getFileSize(), mediaFilePath.length());
        Asserts.assertEquals(eventCaptor.getValue().getMedia(), updatedMedia);
        Asserts.assertEquals(eventCaptor.getValue().getByAdminId(), 11L);
        Asserts.assertEquals(eventCaptor.getValue().getByUserId(), 22L);

        InOrder inOrder = inOrder(
            mediaValidator,
            validMediaCondition,
            fileSystemManager,
            requestToModelConverter,
            mediaService,
            eventHandlerManager
        );
        inOrder.verify(mediaValidator).validate(790L, request);
        inOrder.verify(mediaValidator).validateMediaId(790L);
        inOrder.verify(validMediaCondition).test(media);
        inOrder.verify(fileSystemManager).getMediaFilePath(
            MediaType.VIDEO.getFolder(),
            "video.mp4"
        );
        inOrder.verify(requestToModelConverter).toModel(request);
        inOrder.verify(mediaService).updateMedia(790L, updateMediaModel);
        inOrder.verify(eventHandlerManager).handleEvent(any(MediaUpdatedEvent.class));

        verifyNoMoreInteractions(validMediaCondition);
    }

    @Test
    public void updateMediaNameTest() throws Exception {
        // given
        @SuppressWarnings("unchecked")
        Predicate<MediaModel> validMediaCondition = mock(Predicate.class);
        UpdateMediaRequest request = new UpdateMediaRequest();
        request.setTitle("named title");
        MediaModel media = MediaModel.builder()
            .id(791L)
            .name("named-poster.png")
            .type(MediaType.IMAGE)
            .build();
        MediaModel updatedMedia = MediaModel.builder()
            .id(791L)
            .name("named-poster.png")
            .title("named title")
            .build();
        UpdateMediaModel updateMediaModel = UpdateMediaModel.builder()
            .title("named title")
            .fileSize(14L)
            .build();
        File mediaFilePath = File.createTempFile("update-media-name-", ".png");
        mediaFilePath.deleteOnExit();
        Files.write(
            mediaFilePath.toPath(),
            "hello world!!!".getBytes(StandardCharsets.UTF_8)
        );

        when(mediaValidator.validateMediaNameAndGet(1L, 2L, "named-poster.png"))
            .thenReturn(media);
        when(validMediaCondition.test(media)).thenReturn(true);
        when(
            fileSystemManager.getMediaFilePath(
                MediaType.IMAGE.getFolder(),
                "named-poster.png"
            )
        ).thenReturn(mediaFilePath);
        when(requestToModelConverter.toModel(request))
            .thenReturn(updateMediaModel);
        when(mediaService.updateMedia(791L, updateMediaModel))
            .thenReturn(updatedMedia);

        // when
        instance.updateMedia(
            1L,
            2L,
            "named-poster.png",
            request,
            validMediaCondition
        );

        // then
        ArgumentCaptor<MediaUpdatedEvent> eventCaptor =
            ArgumentCaptor.forClass(MediaUpdatedEvent.class);

        verify(mediaValidator).validateMediaNameAndGet(1L, 2L, "named-poster.png");
        verify(mediaValidator).validate(791L, request);
        verify(validMediaCondition).test(media);
        verify(fileSystemManager).getMediaFilePath(
            MediaType.IMAGE.getFolder(),
            "named-poster.png"
        );
        verify(requestToModelConverter).toModel(request);
        verify(mediaService).updateMedia(791L, updateMediaModel);
        verify(eventHandlerManager).handleEvent(eventCaptor.capture());

        Asserts.assertEquals(request.getFileSize(), mediaFilePath.length());
        Asserts.assertEquals(eventCaptor.getValue().getMedia(), updatedMedia);
        Asserts.assertEquals(eventCaptor.getValue().getByAdminId(), 1L);
        Asserts.assertEquals(eventCaptor.getValue().getByUserId(), 2L);

        InOrder inOrder = inOrder(
            mediaValidator,
            validMediaCondition,
            fileSystemManager,
            requestToModelConverter,
            mediaService,
            eventHandlerManager
        );
        inOrder.verify(mediaValidator)
            .validateMediaNameAndGet(1L, 2L, "named-poster.png");
        inOrder.verify(mediaValidator).validate(791L, request);
        inOrder.verify(validMediaCondition).test(media);
        inOrder.verify(fileSystemManager).getMediaFilePath(
            MediaType.IMAGE.getFolder(),
            "named-poster.png"
        );
        inOrder.verify(requestToModelConverter).toModel(request);
        inOrder.verify(mediaService).updateMedia(791L, updateMediaModel);
        inOrder.verify(eventHandlerManager).handleEvent(any(MediaUpdatedEvent.class));

        verifyNoMoreInteractions(validMediaCondition);
    }

    @Test
    public void updateMediaStatusTest() {
        // given
        MediaModel updatedMedia = MediaModel.builder()
            .id(900L)
            .name("status-media.png")
            .status("INACTIVE")
            .build();
        when(mediaService.updateMediaStatus(900L, "INACTIVE"))
            .thenReturn(updatedMedia);

        // when
        instance.updateMediaStatus(11L, 22L, 900L, "INACTIVE");

        // then
        ArgumentCaptor<MediaUpdatedEvent> eventCaptor =
            ArgumentCaptor.forClass(MediaUpdatedEvent.class);

        verify(mediaService).updateMediaStatus(900L, "INACTIVE");
        verify(eventHandlerManager).handleEvent(eventCaptor.capture());
        Asserts.assertEquals(eventCaptor.getValue().getMedia(), updatedMedia);
        Asserts.assertEquals(eventCaptor.getValue().getByAdminId(), 11L);
        Asserts.assertEquals(eventCaptor.getValue().getByUserId(), 22L);

        InOrder inOrder = inOrder(mediaService, eventHandlerManager);
        inOrder.verify(mediaService).updateMediaStatus(900L, "INACTIVE");
        inOrder.verify(eventHandlerManager).handleEvent(any(MediaUpdatedEvent.class));
    }

    @Test
    public void updateMediaPublicTest() {
        // given: an existing, owned media becomes public
        @SuppressWarnings("unchecked")
        Predicate<MediaModel> validMediaCondition = mock(Predicate.class);
        MediaModel media = MediaModel.builder()
            .id(911L)
            .name("visibility-media.png")
            .publicMedia(false)
            .build();
        MediaModel updatedMedia = MediaModel.builder()
            .id(911L)
            .name("visibility-media.png")
            .publicMedia(true)
            .build();
        when(mediaValidator.validateMediaNameAndGet(1L, 2L, "visibility-media.png"))
            .thenReturn(media);
        when(validMediaCondition.test(media)).thenReturn(true);
        when(mediaService.updateMediaPublicIfExists(911L, true))
            .thenReturn(updatedMedia);

        // when
        instance.updateMediaPublic(
            1L,
            2L,
            "visibility-media.png",
            true,
            validMediaCondition
        );

        // then: the media must actually become public, not just accepted
        ArgumentCaptor<MediaUpdatedEvent> eventCaptor =
            ArgumentCaptor.forClass(MediaUpdatedEvent.class);
        verify(mediaValidator).validateMediaNameAndGet(1L, 2L, "visibility-media.png");
        verify(validMediaCondition).test(media);
        verify(mediaService).updateMediaPublicIfExists(911L, true);
        verify(eventHandlerManager).handleEvent(eventCaptor.capture());
        Asserts.assertEquals(eventCaptor.getValue().getMedia(), updatedMedia);
        Asserts.assertEquals(eventCaptor.getValue().getByAdminId(), 1L);
        Asserts.assertEquals(eventCaptor.getValue().getByUserId(), 2L);

        InOrder inOrder = inOrder(
            mediaValidator,
            validMediaCondition,
            mediaService,
            eventHandlerManager
        );
        inOrder.verify(mediaValidator).validateMediaNameAndGet(1L, 2L, "visibility-media.png");
        inOrder.verify(validMediaCondition).test(media);
        inOrder.verify(mediaService).updateMediaPublicIfExists(911L, true);
        inOrder.verify(eventHandlerManager).handleEvent(any(MediaUpdatedEvent.class));

        verifyNoMoreInteractions(validMediaCondition);
    }

    @Test
    public void updateMediaPublicShouldThrowWhenMediaConditionInvalidTest() {
        // given: caller does not own/cannot access this media
        @SuppressWarnings("unchecked")
        Predicate<MediaModel> validMediaCondition = mock(Predicate.class);
        MediaModel media = MediaModel.builder()
            .id(912L)
            .name("forbidden-media.png")
            .build();
        when(mediaValidator.validateMediaNameAndGet(1L, 2L, "forbidden-media.png"))
            .thenReturn(media);
        when(validMediaCondition.test(media)).thenReturn(false);

        // when: trying to change visibility of a media the caller cannot access
        Throwable e = Asserts.assertThrows(() ->
            instance.updateMediaPublic(
                1L,
                2L,
                "forbidden-media.png",
                true,
                validMediaCondition
            )
        );

        // then: the visibility must not be changed
        Asserts.assertEqualsType(e, MediaNotFoundException.class);
        verify(mediaValidator).validateMediaNameAndGet(1L, 2L, "forbidden-media.png");
        verify(validMediaCondition).test(media);
        verifyNoMoreInteractions(validMediaCondition);
    }

    @Test
    public void isMediaPublicTest() {
        // given: a media that is currently public
        @SuppressWarnings("unchecked")
        Predicate<MediaModel> validMediaCondition = mock(Predicate.class);
        MediaModel media = MediaModel.builder()
            .id(913L)
            .name("public-check-media.png")
            .publicMedia(true)
            .build();
        when(mediaValidator.validateMediaNameAndGet(1L, 2L, "public-check-media.png"))
            .thenReturn(media);
        when(validMediaCondition.test(media)).thenReturn(true);

        // when
        boolean actual = instance.isMediaPublic(
            1L,
            2L,
            "public-check-media.png",
            validMediaCondition
        );

        // then: the reported visibility must reflect the media's own state
        Asserts.assertTrue(actual);
        verify(mediaValidator).validateMediaNameAndGet(1L, 2L, "public-check-media.png");
        verify(validMediaCondition).test(media);
        verifyNoMoreInteractions(validMediaCondition);
    }

    @Test
    public void isMediaPublicShouldThrowWhenMediaConditionInvalidTest() {
        // given: caller does not own/cannot access this media
        @SuppressWarnings("unchecked")
        Predicate<MediaModel> validMediaCondition = mock(Predicate.class);
        MediaModel media = MediaModel.builder()
            .id(914L)
            .name("forbidden-check-media.png")
            .build();
        when(mediaValidator.validateMediaNameAndGet(1L, 2L, "forbidden-check-media.png"))
            .thenReturn(media);
        when(validMediaCondition.test(media)).thenReturn(false);

        // when
        Throwable e = Asserts.assertThrows(() ->
            instance.isMediaPublic(
                1L,
                2L,
                "forbidden-check-media.png",
                validMediaCondition
            )
        );

        // then
        Asserts.assertEqualsType(e, MediaNotFoundException.class);
        verify(mediaValidator).validateMediaNameAndGet(1L, 2L, "forbidden-check-media.png");
        verify(validMediaCondition).test(media);
        verifyNoMoreInteractions(validMediaCondition);
    }

    @Test
    public void getMediaFileSizeTest() throws Exception {
        // given
        MediaModel media = MediaModel.builder()
            .id(901L)
            .name("file-size.png")
            .type(MediaType.IMAGE)
            .build();
        File mediaFilePath = File.createTempFile("get-media-file-size-", ".png");
        mediaFilePath.deleteOnExit();
        Files.write(
            mediaFilePath.toPath(),
            "file-size-data".getBytes(StandardCharsets.UTF_8)
        );
        when(
            fileSystemManager.getMediaFilePath(
                MediaType.IMAGE.getFolder(),
                "file-size.png"
            )
        ).thenReturn(mediaFilePath);

        // when
        long actual = instance.getMediaFileSize(media);

        // then
        Asserts.assertEquals(actual, mediaFilePath.length());
        verify(fileSystemManager).getMediaFilePath(
            MediaType.IMAGE.getFolder(),
            "file-size.png"
        );
    }

    @Test
    public void getMediaFileSizeWhenFileNotOnLocalDiskTest() {
        // given: the media file is stored by a plugin (e.g. S3)
        MediaModel media = MediaModel.builder()
            .id(905L)
            .name("cloud-file-size.png")
            .type(MediaType.IMAGE)
            .fileSize(4096L)
            .build();
        when(
            fileSystemManager.getMediaFilePath(
                MediaType.IMAGE.getFolder(),
                "cloud-file-size.png"
            )
        ).thenReturn(new File("not-existed-folder/cloud-file-size.png"));

        // when
        long actual = instance.getMediaFileSize(media);

        // then: the stored file size is kept, not reset to 0
        Asserts.assertEquals(actual, 4096L);
        verify(fileSystemManager).getMediaFilePath(
            MediaType.IMAGE.getFolder(),
            "cloud-file-size.png"
        );
    }

    @Test
    public void removeMediaByIdUseMediaUpDownloaderDeleteWhenSupportedTest()
        throws Exception {
        // given: the media is permanently deleted and the configured
        // up-downloader stores files by itself
        MediaUpDownloader mediaUpDownloader = mock(MediaUpDownloader.class);
        MediaModel removedMedia = MediaModel.builder()
            .id(908L)
            .name("cloud-deleted-media.png")
            .type(MediaType.IMAGE)
            .status("DELETED")
            .build();
        File localFilePath = File.createTempFile(
            "remove-media-by-id-cloud-",
            ".png"
        );
        localFilePath.deleteOnExit();
        when(mediaService.removeMedia(908L)).thenReturn(removedMedia);
        when(settingService.getMediaUpDownloaderName()).thenReturn("cloud");
        when(mediaUpDownloaderManager.getMediaUpDownloaderByName("cloud"))
            .thenReturn(mediaUpDownloader);
        when(mediaUpDownloader.isDeleteSupported()).thenReturn(true);
        when(
            fileSystemManager.getMediaFilePath(
                MediaType.IMAGE.getFolder(),
                "cloud-deleted-media.png"
            )
        ).thenReturn(localFilePath);

        // when
        instance.removeMediaById(11L, 22L, 908L, true);

        // then: the plugin deletes the file, the local disk is not touched
        ArgumentCaptor<MediaDeleteArguments> argumentsCaptor =
            ArgumentCaptor.forClass(MediaDeleteArguments.class);
        InOrder inOrder = inOrder(
            mediaService,
            mediaUpDownloader,
            eventHandlerManager
        );
        inOrder.verify(mediaService).removeMedia(908L);
        inOrder.verify(mediaService).removeMediaPermanently(908L);
        inOrder.verify(mediaUpDownloader).isDeleteSupported();
        verify(settingService).getMediaUpDownloaderName();
        verify(mediaUpDownloaderManager).getMediaUpDownloaderByName("cloud");
        inOrder.verify(mediaUpDownloader).delete(argumentsCaptor.capture());
        inOrder.verify(eventHandlerManager).handleEvent(
            any(MediaRemovedEvent.class)
        );
        verify(fileSystemManager, never()).getMediaFilePath(
            MediaType.IMAGE.getFolder(),
            "cloud-deleted-media.png"
        );
        Asserts.assertTrue(localFilePath.exists());

        MediaDeleteArguments arguments = argumentsCaptor.getValue();
        Asserts.assertEquals(arguments.getByAdminId(), 11L);
        Asserts.assertEquals(arguments.getByUserId(), 22L);
        Asserts.assertEquals(arguments.getMedia(), removedMedia);
        verifyNoMoreInteractions(mediaUpDownloader);
    }

    @Test
    public void removeMediaByNameUseMediaUpDownloaderDeleteWhenSupportedTest() {
        // given
        MediaUpDownloader mediaUpDownloader = mock(MediaUpDownloader.class);
        MediaModel removedMedia = MediaModel.builder()
            .id(909L)
            .name("cloud-deleted-by-name.png")
            .type(MediaType.IMAGE)
            .status("DELETED")
            .build();
        when(
            mediaService.removeMedia(11L, 22L, "cloud-deleted-by-name.png")
        ).thenReturn(removedMedia);
        when(settingService.getMediaUpDownloaderName()).thenReturn("cloud");
        when(mediaUpDownloaderManager.getMediaUpDownloaderByName("cloud"))
            .thenReturn(mediaUpDownloader);
        when(mediaUpDownloader.isDeleteSupported()).thenReturn(true);

        // when
        instance.removeMediaByName(
            11L,
            22L,
            "cloud-deleted-by-name.png",
            true
        );

        // then
        ArgumentCaptor<MediaDeleteArguments> argumentsCaptor =
            ArgumentCaptor.forClass(MediaDeleteArguments.class);
        verify(mediaService).removeMedia(
            11L,
            22L,
            "cloud-deleted-by-name.png"
        );
        verify(mediaService).removeMediaPermanently(909L);
        verify(settingService).getMediaUpDownloaderName();
        verify(mediaUpDownloaderManager).getMediaUpDownloaderByName("cloud");
        verify(mediaUpDownloader).delete(argumentsCaptor.capture());
        verify(fileSystemManager, never()).getMediaFilePath(
            MediaType.IMAGE.getFolder(),
            "cloud-deleted-by-name.png"
        );
        verify(eventHandlerManager).handleEvent(any(MediaRemovedEvent.class));
        Asserts.assertEquals(argumentsCaptor.getValue().getMedia(), removedMedia);
    }

    @Test
    public void removeMediaByIdTest() {
        // given
        MediaModel removedMedia = MediaModel.builder()
            .id(902L)
            .name("removed-media.png")
            .type(MediaType.IMAGE)
            .status("ACTIVE")
            .build();
        when(mediaService.removeMedia(902L)).thenReturn(removedMedia);

        // when
        instance.removeMediaById(11L, 22L, 902L, false);

        // then
        ArgumentCaptor<MediaRemovedEvent> eventCaptor =
            ArgumentCaptor.forClass(MediaRemovedEvent.class);

        verify(mediaService).removeMedia(902L);
        verify(eventHandlerManager).handleEvent(eventCaptor.capture());
        Asserts.assertEquals(eventCaptor.getValue().getMedia(), removedMedia);
        Asserts.assertEquals(eventCaptor.getValue().getByAdminId(), 11L);
        Asserts.assertEquals(eventCaptor.getValue().getByUserId(), 22L);

        InOrder inOrder = inOrder(mediaService, eventHandlerManager);
        inOrder.verify(mediaService).removeMedia(902L);
        inOrder.verify(eventHandlerManager).handleEvent(any(MediaRemovedEvent.class));
    }

    @Test
    public void removeMediaByIdShouldDeleteFileWhenDeletedTest()
        throws Exception {
        // given
        MediaModel removedMedia = MediaModel.builder()
            .id(904L)
            .name("deleted-media.png")
            .type(MediaType.IMAGE)
            .status("DELETED")
            .build();
        File mediaFilePath = File.createTempFile(
            "remove-media-by-id-",
            ".png"
        );
        Files.write(
            mediaFilePath.toPath(),
            "deleted-media".getBytes(StandardCharsets.UTF_8)
        );
        Asserts.assertTrue(mediaFilePath.exists());

        when(mediaService.removeMedia(904L)).thenReturn(removedMedia);
        when(
            fileSystemManager.getMediaFilePath(
                MediaType.IMAGE.getFolder(),
                "deleted-media.png"
            )
        ).thenReturn(mediaFilePath);

        // when
        instance.removeMediaById(11L, 22L, 904L, true);

        // then
        ArgumentCaptor<MediaRemovedEvent> eventCaptor =
            ArgumentCaptor.forClass(MediaRemovedEvent.class);

        verify(mediaService).removeMedia(904L);
        verify(fileSystemManager).getMediaFilePath(
            MediaType.IMAGE.getFolder(),
            "deleted-media.png"
        );
        verify(eventHandlerManager).handleEvent(eventCaptor.capture());
        Asserts.assertFalse(mediaFilePath.exists());
        Asserts.assertEquals(eventCaptor.getValue().getMedia(), removedMedia);
        Asserts.assertEquals(eventCaptor.getValue().getByAdminId(), 11L);
        Asserts.assertEquals(eventCaptor.getValue().getByUserId(), 22L);

        InOrder inOrder = inOrder(
            mediaService,
            fileSystemManager,
            eventHandlerManager
        );
        inOrder.verify(mediaService).removeMedia(904L);
        inOrder.verify(mediaService).removeMediaPermanently(904L);
        verify(settingService).getMediaUpDownloaderName();
        verify(mediaUpDownloaderManager).getMediaUpDownloaderByName(null);
        inOrder.verify(fileSystemManager).getMediaFilePath(
            MediaType.IMAGE.getFolder(),
            "deleted-media.png"
        );
        inOrder.verify(eventHandlerManager).handleEvent(
            any(MediaRemovedEvent.class)
        );
    }

    @Test
    public void removeMediaByIdPermanentlyDeletesFileWhenSettingAllowsTest()
        throws Exception {
        // given: the setting allows permanently deleting media files and
        // the media has already been soft-deleted
        MediaModel removedMedia = MediaModel.builder()
            .id(906L)
            .name("permanently-deleted-media.png")
            .type(MediaType.IMAGE)
            .status("DELETED")
            .build();
        File mediaFilePath = File.createTempFile(
            "remove-media-by-id-setting-allow-",
            ".png"
        );
        Files.write(
            mediaFilePath.toPath(),
            "deleted-media".getBytes(StandardCharsets.UTF_8)
        );
        Asserts.assertTrue(mediaFilePath.exists());

        when(settingService.isAllowPermanentlyDeleteMedia())
            .thenReturn(true);
        when(mediaService.removeMedia(906L)).thenReturn(removedMedia);
        when(
            fileSystemManager.getMediaFilePath(
                MediaType.IMAGE.getFolder(),
                "permanently-deleted-media.png"
            )
        ).thenReturn(mediaFilePath);

        // when: removing by id without explicitly choosing deleteFile
        instance.removeMediaById(11L, 22L, 906L);

        // then: the setting is honored and the file is actually removed
        // from disk
        Asserts.assertFalse(mediaFilePath.exists());
        verify(settingService).isAllowPermanentlyDeleteMedia();
        verify(mediaService).removeMedia(906L);
        verify(mediaService).removeMediaPermanently(906L);
        verify(settingService).getMediaUpDownloaderName();
        verify(mediaUpDownloaderManager).getMediaUpDownloaderByName(null);
        verify(fileSystemManager).getMediaFilePath(
            MediaType.IMAGE.getFolder(),
            "permanently-deleted-media.png"
        );
        verify(eventHandlerManager).handleEvent(any(MediaRemovedEvent.class));
    }

    @Test
    public void removeMediaByIdKeepsFileWhenSettingDisallowsTest() {
        // given: the setting forbids permanently deleting media files,
        // even though the media has already been soft-deleted
        MediaModel removedMedia = MediaModel.builder()
            .id(907L)
            .name("kept-media.png")
            .type(MediaType.IMAGE)
            .status("DELETED")
            .build();

        when(settingService.isAllowPermanentlyDeleteMedia())
            .thenReturn(false);
        when(mediaService.removeMedia(907L)).thenReturn(removedMedia);

        // when
        instance.removeMediaById(11L, 22L, 907L);

        // then: the media is only soft-removed, the file must not be
        // touched at all
        verify(settingService).isAllowPermanentlyDeleteMedia();
        verify(mediaService).removeMedia(907L);
        verify(eventHandlerManager).handleEvent(any(MediaRemovedEvent.class));
    }

    @Test
    public void removeMediaByNameTest() {
        // given
        MediaModel removedMedia = MediaModel.builder()
            .id(903L)
            .name("removed-by-name.png")
            .type(MediaType.IMAGE)
            .status("ACTIVE")
            .build();
        when(mediaService.removeMedia(1L, 2L, "removed-by-name.png"))
            .thenReturn(removedMedia);

        // when
        instance.removeMediaByName(1L, 2L, "removed-by-name.png", false);

        // then
        ArgumentCaptor<MediaRemovedEvent> eventCaptor =
            ArgumentCaptor.forClass(MediaRemovedEvent.class);

        verify(mediaService).removeMedia(1L, 2L, "removed-by-name.png");
        verify(eventHandlerManager).handleEvent(eventCaptor.capture());
        Asserts.assertEquals(eventCaptor.getValue().getMedia(), removedMedia);
        Asserts.assertEquals(eventCaptor.getValue().getByAdminId(), 1L);
        Asserts.assertEquals(eventCaptor.getValue().getByUserId(), 2L);

        InOrder inOrder = inOrder(mediaService, eventHandlerManager);
        inOrder.verify(mediaService).removeMedia(1L, 2L, "removed-by-name.png");
        inOrder.verify(eventHandlerManager).handleEvent(any(MediaRemovedEvent.class));
    }

    @Test
    public void removeMediaByNameShouldDeleteFileWhenDeletedTest()
        throws Exception {
        // given
        MediaModel removedMedia = MediaModel.builder()
            .id(905L)
            .name("deleted-by-name.png")
            .type(MediaType.IMAGE)
            .status("DELETED")
            .build();
        File mediaFilePath = File.createTempFile(
            "remove-media-by-name-",
            ".png"
        );
        Files.write(
            mediaFilePath.toPath(),
            "deleted-media".getBytes(StandardCharsets.UTF_8)
        );
        Asserts.assertTrue(mediaFilePath.exists());

        when(mediaService.removeMedia(1L, 2L, "deleted-by-name.png"))
            .thenReturn(removedMedia);
        when(
            fileSystemManager.getMediaFilePath(
                MediaType.IMAGE.getFolder(),
                "deleted-by-name.png"
            )
        ).thenReturn(mediaFilePath);

        // when
        instance.removeMediaByName(1L, 2L, "deleted-by-name.png", true);

        // then
        ArgumentCaptor<MediaRemovedEvent> eventCaptor =
            ArgumentCaptor.forClass(MediaRemovedEvent.class);

        verify(mediaService).removeMedia(1L, 2L, "deleted-by-name.png");
        verify(fileSystemManager).getMediaFilePath(
            MediaType.IMAGE.getFolder(),
            "deleted-by-name.png"
        );
        verify(eventHandlerManager).handleEvent(eventCaptor.capture());
        Asserts.assertFalse(mediaFilePath.exists());
        Asserts.assertEquals(eventCaptor.getValue().getMedia(), removedMedia);

        InOrder inOrder = inOrder(
            mediaService,
            fileSystemManager,
            eventHandlerManager
        );
        inOrder.verify(mediaService).removeMedia(1L, 2L, "deleted-by-name.png");
        inOrder.verify(mediaService).removeMediaPermanently(905L);
        verify(settingService).getMediaUpDownloaderName();
        verify(mediaUpDownloaderManager).getMediaUpDownloaderByName(null);
        inOrder.verify(fileSystemManager).getMediaFilePath(
            MediaType.IMAGE.getFolder(),
            "deleted-by-name.png"
        );
        inOrder.verify(eventHandlerManager).handleEvent(
            any(MediaRemovedEvent.class)
        );
    }

    @Test
    public void removeMediaByNamePermanentlyDeletesFileWhenSettingAllowsTest()
        throws Exception {
        // given: the setting allows permanently deleting media files and
        // the media has already been soft-deleted
        MediaModel removedMedia = MediaModel.builder()
            .id(908L)
            .name("permanently-deleted-by-name.png")
            .type(MediaType.IMAGE)
            .status("DELETED")
            .build();
        File mediaFilePath = File.createTempFile(
            "remove-media-by-name-setting-allow-",
            ".png"
        );
        Files.write(
            mediaFilePath.toPath(),
            "deleted-media".getBytes(StandardCharsets.UTF_8)
        );
        Asserts.assertTrue(mediaFilePath.exists());

        when(settingService.isAllowPermanentlyDeleteMedia())
            .thenReturn(true);
        when(mediaService.removeMedia(1L, 2L, "permanently-deleted-by-name.png"))
            .thenReturn(removedMedia);
        when(
            fileSystemManager.getMediaFilePath(
                MediaType.IMAGE.getFolder(),
                "permanently-deleted-by-name.png"
            )
        ).thenReturn(mediaFilePath);

        // when: removing by name without explicitly choosing deleteFile
        instance.removeMediaByName(1L, 2L, "permanently-deleted-by-name.png");

        // then: the setting is honored and the file is actually removed
        // from disk
        Asserts.assertFalse(mediaFilePath.exists());
        verify(settingService).isAllowPermanentlyDeleteMedia();
        verify(mediaService).removeMedia(1L, 2L, "permanently-deleted-by-name.png");
        verify(mediaService).removeMediaPermanently(908L);
        verify(settingService).getMediaUpDownloaderName();
        verify(mediaUpDownloaderManager).getMediaUpDownloaderByName(null);
        verify(fileSystemManager).getMediaFilePath(
            MediaType.IMAGE.getFolder(),
            "permanently-deleted-by-name.png"
        );
        verify(eventHandlerManager).handleEvent(any(MediaRemovedEvent.class));
    }

    @Test
    public void removeMediaByNameKeepsFileWhenSettingDisallowsTest() {
        // given: the setting forbids permanently deleting media files,
        // even though the media has already been soft-deleted
        MediaModel removedMedia = MediaModel.builder()
            .id(909L)
            .name("kept-by-name.png")
            .type(MediaType.IMAGE)
            .status("DELETED")
            .build();

        when(settingService.isAllowPermanentlyDeleteMedia())
            .thenReturn(false);
        when(mediaService.removeMedia(1L, 2L, "kept-by-name.png"))
            .thenReturn(removedMedia);

        // when
        instance.removeMediaByName(1L, 2L, "kept-by-name.png");

        // then: the media is only soft-removed, the file must not be
        // touched at all
        verify(settingService).isAllowPermanentlyDeleteMedia();
        verify(mediaService).removeMedia(1L, 2L, "kept-by-name.png");
        verify(eventHandlerManager).handleEvent(any(MediaRemovedEvent.class));
    }

    @Test
    public void getMediaByNameUseMediaUpDownloaderWhenSupportedTest()
        throws Exception {
        // given
        RequestArguments requestArguments = mock(RequestArguments.class);
        MediaUpDownloader mediaUpDownloader = mock(MediaUpDownloader.class);
        @SuppressWarnings("unchecked")
        Predicate<MediaModel> validMediaCondition = mock(Predicate.class);
        MediaModel media = MediaModel.builder()
            .id(903L)
            .name("downloaded.png")
            .type(MediaType.IMAGE)
            .publicMedia(false)
            .build();
        when(mediaService.getMediaByName(1L, 2L, "downloaded.png"))
            .thenReturn(media);
        when(validMediaCondition.test(media)).thenReturn(true);
        when(settingService.getMediaUpDownloaderName()).thenReturn("cloud");
        when(mediaUpDownloaderManager.getMediaUpDownloaderByName("cloud"))
            .thenReturn(mediaUpDownloader);
        when(mediaUpDownloader.isDownloadSupported()).thenReturn(true);

        // when
        instance.getMediaByName(
            requestArguments,
            1L,
            2L,
            "downloaded.png",
            true,
            validMediaCondition
        );

        // then
        ArgumentCaptor<MediaDownloadArguments> argumentsCaptor =
            ArgumentCaptor.forClass(MediaDownloadArguments.class);
        ArgumentCaptor<ValidateMediaOwnerEvent> eventCaptor =
            ArgumentCaptor.forClass(ValidateMediaOwnerEvent.class);
        verify(mediaValidator).validateMediaName("downloaded.png");
        verify(mediaService).getMediaByName(1L, 2L, "downloaded.png");
        verify(mediaService).isAccessToOwnerOnlyByMediaId(903L);
        verify(validMediaCondition).test(media);
        verify(eventHandlerManager).handleEvent(eventCaptor.capture());
        verify(settingService).getMediaUpDownloaderName();
        verify(mediaUpDownloaderManager).getMediaUpDownloaderByName("cloud");
        verify(mediaUpDownloader).isDownloadSupported();
        verify(mediaUpDownloader).download(argumentsCaptor.capture());

        ValidateMediaOwnerEvent event = eventCaptor.getValue();
        Asserts.assertEquals(event.getByAdminId(), 1L);
        Asserts.assertEquals(event.getByUserId(), 2L);
        Asserts.assertEquals(event.getMedia(), media);

        MediaDownloadArguments arguments = argumentsCaptor.getValue();
        Asserts.assertEquals(arguments.getRequestArguments(), requestArguments);
        Asserts.assertEquals(arguments.getByAdminId(), 1L);
        Asserts.assertEquals(arguments.getByUserId(), 2L);
        Asserts.assertEquals(arguments.getMedia(), media);
        Asserts.assertEquals(arguments.getRequestedName(), "downloaded.png");
        Asserts.assertTrue(arguments.isExposePrivateMedia());
        Asserts.assertEquals(arguments.getValidMediaCondition(), validMediaCondition);

        verifyNoMoreInteractions(
            requestArguments,
            mediaUpDownloader,
            validMediaCondition
        );
    }

    @Test
    public void getMediaByNameWhenNotAccessibleShouldNotDownloadTest() {
        // given
        RequestArguments requestArguments = mock(RequestArguments.class);
        @SuppressWarnings("unchecked")
        Predicate<MediaModel> validMediaCondition = mock(Predicate.class);
        MediaModel media = MediaModel.builder()
            .id(906L)
            .name("private.png")
            .type(MediaType.IMAGE)
            .ownerUserId(3L)
            .publicMedia(false)
            .build();
        when(mediaService.getMediaByName(0L, 2L, "private.png"))
            .thenReturn(media);

        // when
        Throwable e = Asserts.assertThrows(() ->
            instance.getMediaByName(
                requestArguments,
                0L,
                2L,
                "private.png",
                false,
                validMediaCondition
            )
        );

        // then
        ArgumentCaptor<CheckMediaAccessEvent> eventCaptor =
            ArgumentCaptor.forClass(CheckMediaAccessEvent.class);
        Asserts.assertEqualsType(e, MediaNotFoundException.class);
        verify(mediaValidator).validateMediaName("private.png");
        verify(mediaService).getMediaByName(0L, 2L, "private.png");
        verify(eventHandlerManager).handleEvent(eventCaptor.capture());

        CheckMediaAccessEvent event = eventCaptor.getValue();
        Asserts.assertEquals(event.getRequestArguments(), requestArguments);
        Asserts.assertEquals(event.getByAdminId(), 0L);
        Asserts.assertEquals(event.getByUserId(), 2L);
        Asserts.assertEquals(event.getMedia(), media);

        verifyNoMoreInteractions(requestArguments, validMediaCondition);
    }

    @Test
    public void getMediaByNameWhenMediaNotFoundShouldNotAskHandlersTest() {
        // given
        RequestArguments requestArguments = mock(RequestArguments.class);
        @SuppressWarnings("unchecked")
        Predicate<MediaModel> validMediaCondition = mock(Predicate.class);
        when(mediaService.getMediaByName(0L, 2L, "missing.png"))
            .thenReturn(null);

        // when
        Throwable e = Asserts.assertThrows(() ->
            instance.getMediaByName(
                requestArguments,
                0L,
                2L,
                "missing.png",
                true,
                validMediaCondition
            )
        );

        // then
        Asserts.assertEqualsType(e, MediaNotFoundException.class);
        verify(mediaValidator).validateMediaName("missing.png");
        verify(mediaService).getMediaByName(0L, 2L, "missing.png");
        verify(eventHandlerManager, never()).handleEvent(any());
        verifyNoMoreInteractions(requestArguments, validMediaCondition);
    }

    @Test
    public void getMediaByNameWhenAccessibleShouldNotAskHandlersTest()
        throws Exception {
        // given
        RequestArguments requestArguments = mock(RequestArguments.class);
        MediaUpDownloader mediaUpDownloader = mock(MediaUpDownloader.class);
        @SuppressWarnings("unchecked")
        Predicate<MediaModel> validMediaCondition = mock(Predicate.class);
        MediaModel media = MediaModel.builder()
            .id(910L)
            .name("public.png")
            .type(MediaType.IMAGE)
            .ownerUserId(3L)
            .publicMedia(true)
            .build();
        when(mediaService.getMediaByName(0L, 2L, "public.png"))
            .thenReturn(media);
        when(mediaService.isAccessToOwnerOnlyByMediaId(910L))
            .thenReturn(false);
        when(validMediaCondition.test(media)).thenReturn(true);
        when(settingService.getMediaUpDownloaderName()).thenReturn("cloud");
        when(mediaUpDownloaderManager.getMediaUpDownloaderByName("cloud"))
            .thenReturn(mediaUpDownloader);
        when(mediaUpDownloader.isDownloadSupported()).thenReturn(true);

        // when
        instance.getMediaByName(
            requestArguments,
            0L,
            2L,
            "public.png",
            false,
            validMediaCondition
        );

        // then
        verify(mediaValidator).validateMediaName("public.png");
        verify(mediaService).getMediaByName(0L, 2L, "public.png");
        verify(mediaService).isAccessToOwnerOnlyByMediaId(910L);
        verify(validMediaCondition).test(media);
        verify(eventHandlerManager, never())
            .handleEvent(isA(CheckMediaAccessEvent.class));
        verify(eventHandlerManager)
            .handleEvent(isA(ValidateMediaOwnerEvent.class));
        verify(settingService).getMediaUpDownloaderName();
        verify(mediaUpDownloaderManager).getMediaUpDownloaderByName("cloud");
        verify(mediaUpDownloader).isDownloadSupported();
        verify(mediaUpDownloader).download(any(MediaDownloadArguments.class));
        verifyNoMoreInteractions(
            requestArguments,
            mediaUpDownloader,
            validMediaCondition
        );
    }

    @Test
    public void getMediaByNameWhenHandlerGrantsAccessShouldDownloadTest()
        throws Exception {
        // given
        RequestArguments requestArguments = mock(RequestArguments.class);
        MediaUpDownloader mediaUpDownloader = mock(MediaUpDownloader.class);
        @SuppressWarnings("unchecked")
        Predicate<MediaModel> validMediaCondition = mock(Predicate.class);
        MediaModel media = MediaModel.builder()
            .id(907L)
            .name("chat.png")
            .type(MediaType.IMAGE)
            .ownerUserId(3L)
            .publicMedia(false)
            .status("PROTECTED")
            .build();
        when(mediaService.getMediaByName(0L, 2L, "chat.png"))
            .thenReturn(media);
        when(eventHandlerManager.handleEvent(isA(CheckMediaAccessEvent.class)))
            .thenReturn(Boolean.TRUE);
        when(settingService.getMediaUpDownloaderName()).thenReturn("cloud");
        when(mediaUpDownloaderManager.getMediaUpDownloaderByName("cloud"))
            .thenReturn(mediaUpDownloader);
        when(mediaUpDownloader.isDownloadSupported()).thenReturn(true);

        // when
        instance.getMediaByName(
            requestArguments,
            0L,
            2L,
            "chat.png",
            false,
            validMediaCondition
        );

        // then
        ArgumentCaptor<Object> eventCaptor =
            ArgumentCaptor.forClass(Object.class);
        ArgumentCaptor<MediaDownloadArguments> argumentsCaptor =
            ArgumentCaptor.forClass(MediaDownloadArguments.class);
        verify(mediaValidator).validateMediaName("chat.png");
        verify(mediaService).getMediaByName(0L, 2L, "chat.png");
        verify(eventHandlerManager, times(2)).handleEvent(eventCaptor.capture());
        verify(settingService).getMediaUpDownloaderName();
        verify(mediaUpDownloaderManager).getMediaUpDownloaderByName("cloud");
        verify(mediaUpDownloader).isDownloadSupported();
        verify(mediaUpDownloader).download(argumentsCaptor.capture());

        List<Object> events = eventCaptor.getAllValues();
        Asserts.assertEqualsType(events.get(0), CheckMediaAccessEvent.class);
        Asserts.assertEqualsType(events.get(1), ValidateMediaOwnerEvent.class);

        CheckMediaAccessEvent checkEvent = (CheckMediaAccessEvent) events.get(0);
        Asserts.assertEquals(checkEvent.getRequestArguments(), requestArguments);
        Asserts.assertEquals(checkEvent.getByAdminId(), 0L);
        Asserts.assertEquals(checkEvent.getByUserId(), 2L);
        Asserts.assertEquals(checkEvent.getMedia(), media);

        ValidateMediaOwnerEvent validateEvent =
            (ValidateMediaOwnerEvent) events.get(1);
        Asserts.assertEquals(validateEvent.getByUserId(), 2L);
        Asserts.assertEquals(validateEvent.getMedia(), media);

        MediaDownloadArguments arguments = argumentsCaptor.getValue();
        Asserts.assertEquals(arguments.getByUserId(), 2L);
        Asserts.assertEquals(arguments.getMedia(), media);
        Asserts.assertEquals(arguments.getRequestedName(), "chat.png");

        InOrder inOrder = inOrder(eventHandlerManager, mediaUpDownloader);
        inOrder.verify(eventHandlerManager)
            .handleEvent(isA(CheckMediaAccessEvent.class));
        inOrder.verify(eventHandlerManager)
            .handleEvent(isA(ValidateMediaOwnerEvent.class));
        inOrder.verify(mediaUpDownloader).download(any(MediaDownloadArguments.class));

        verifyNoMoreInteractions(
            requestArguments,
            mediaUpDownloader,
            validMediaCondition
        );
    }

    @Test
    public void getMediaByNameWhenHandlerDeniesAccessShouldNotDownloadTest() {
        // given
        RequestArguments requestArguments = mock(RequestArguments.class);
        @SuppressWarnings("unchecked")
        Predicate<MediaModel> validMediaCondition = mock(Predicate.class);
        MediaModel media = MediaModel.builder()
            .id(908L)
            .name("chat.png")
            .type(MediaType.IMAGE)
            .ownerUserId(3L)
            .publicMedia(false)
            .status("PROTECTED")
            .build();
        when(mediaService.getMediaByName(0L, 2L, "chat.png"))
            .thenReturn(media);
        when(eventHandlerManager.handleEvent(isA(CheckMediaAccessEvent.class)))
            .thenReturn(Boolean.FALSE);

        // when
        Throwable e = Asserts.assertThrows(() ->
            instance.getMediaByName(
                requestArguments,
                0L,
                2L,
                "chat.png",
                false,
                validMediaCondition
            )
        );

        // then
        Asserts.assertEqualsType(e, MediaNotFoundException.class);
        verify(mediaValidator).validateMediaName("chat.png");
        verify(mediaService).getMediaByName(0L, 2L, "chat.png");
        verify(eventHandlerManager).handleEvent(isA(CheckMediaAccessEvent.class));
        verify(eventHandlerManager, never())
            .handleEvent(isA(ValidateMediaOwnerEvent.class));
        verify(settingService, never()).getMediaUpDownloaderName();
        verifyNoMoreInteractions(requestArguments, validMediaCondition);
    }

    @Test
    public void getMediaByNameWhenAccessToOwnerOnlyShouldStillAskHandlersTest()
        throws Exception {
        // given
        RequestArguments requestArguments = mock(RequestArguments.class);
        MediaUpDownloader mediaUpDownloader = mock(MediaUpDownloader.class);
        @SuppressWarnings("unchecked")
        Predicate<MediaModel> validMediaCondition = mock(Predicate.class);
        MediaModel media = MediaModel.builder()
            .id(909L)
            .name("owner-only.png")
            .type(MediaType.IMAGE)
            .ownerUserId(3L)
            .publicMedia(true)
            .build();
        when(mediaService.getMediaByName(0L, 2L, "owner-only.png"))
            .thenReturn(media);
        when(mediaService.isAccessToOwnerOnlyByMediaId(909L))
            .thenReturn(true);
        when(eventHandlerManager.handleEvent(isA(CheckMediaAccessEvent.class)))
            .thenReturn(Boolean.TRUE);
        when(settingService.getMediaUpDownloaderName()).thenReturn("cloud");
        when(mediaUpDownloaderManager.getMediaUpDownloaderByName("cloud"))
            .thenReturn(mediaUpDownloader);
        when(mediaUpDownloader.isDownloadSupported()).thenReturn(true);

        // when
        instance.getMediaByName(
            requestArguments,
            0L,
            2L,
            "owner-only.png",
            false,
            validMediaCondition
        );

        // then
        verify(mediaValidator).validateMediaName("owner-only.png");
        verify(mediaService).getMediaByName(0L, 2L, "owner-only.png");
        verify(mediaService).isAccessToOwnerOnlyByMediaId(909L);
        verify(eventHandlerManager).handleEvent(isA(CheckMediaAccessEvent.class));
        verify(eventHandlerManager)
            .handleEvent(isA(ValidateMediaOwnerEvent.class));
        verify(settingService).getMediaUpDownloaderName();
        verify(mediaUpDownloaderManager).getMediaUpDownloaderByName("cloud");
        verify(mediaUpDownloader).isDownloadSupported();
        verify(mediaUpDownloader).download(any(MediaDownloadArguments.class));
        verifyNoMoreInteractions(
            requestArguments,
            mediaUpDownloader,
            validMediaCondition
        );
    }

    @SuppressWarnings("unchecked")
    @Test
    public void getMediaByNameTest() throws Exception {
        // given
        RequestArguments requestArguments = mock(RequestArguments.class);
        AsyncContext asyncContext = mock(AsyncContext.class);
        HttpServletResponse response = mock(HttpServletResponse.class);
        MediaUpDownloader mediaUpDownloader = mock(MediaUpDownloader.class);
        @SuppressWarnings("unchecked")
        Predicate<MediaModel> validMediaCondition = mock(Predicate.class);
        CapturingServletOutputStream outputStream =
            new CapturingServletOutputStream();
        MediaModel media = MediaModel.builder()
            .id(904L)
            .name("private-video.mp4")
            .type(MediaType.VIDEO)
            .ownerUserId(2L)
            .publicMedia(false)
            .build();
        File mediaFilePath = File.createTempFile("get-media-by-name-", ".mp4");
        mediaFilePath.deleteOnExit();
        Files.write(
            mediaFilePath.toPath(),
            "video-content".getBytes(StandardCharsets.UTF_8)
        );

        when(settingService.getMediaUpDownloaderName()).thenReturn("cloud");
        when(mediaUpDownloaderManager.getMediaUpDownloaderByName("cloud"))
            .thenReturn(mediaUpDownloader);
        when(mediaUpDownloader.isDownloadSupported()).thenReturn(false);
        when(mediaService.getMediaByName(1L, 2L, "private-video.mp4"))
            .thenReturn(media);
        when(
            fileSystemManager.getMediaFilePath(
                MediaType.VIDEO.getFolder(),
                "private-video.mp4"
            )
        ).thenReturn(mediaFilePath);
        when(requestArguments.getAsyncContext()).thenReturn(asyncContext);
        when(asyncContext.getResponse()).thenReturn(response);
        when(requestArguments.getHeader("Range")).thenReturn(null);
        when(inputStreamLoader.load(mediaFilePath.toString()))
            .thenReturn(new ByteArrayInputStream(
                "video-content".getBytes(StandardCharsets.UTF_8)
            ));
        when(response.getOutputStream()).thenReturn(outputStream);
        doAnswer(answer -> {
            Object[] arguments = answer.getArguments();
            InputStream inputStream = (InputStream) arguments[0];
            OutputStream out = (OutputStream) arguments[1];
            @SuppressWarnings("unchecked")
            EzyResultCallback<Boolean> callback =
                (EzyResultCallback<Boolean>) arguments[2];
            byte[] data = new byte[64];
            int readBytes = inputStream.read(data);
            if (readBytes > 0) {
                out.write(data, 0, readBytes);
            }
            callback.onResponse(true);
            return null;
        }).when(resourceDownloadManager)
            .drainAsync(
                any(InputStream.class),
                any(OutputStream.class),
                any(EzyResultCallback.class)
            );

        // when
        instance.getMediaByName(
            requestArguments,
            1L,
            2L,
            "private-video.mp4",
            false,
            validMediaCondition
        );

        // then
        ArgumentCaptor<MediaDownloadEvent> eventCaptor =
            ArgumentCaptor.forClass(MediaDownloadEvent.class);

        verify(settingService).getMediaUpDownloaderName();
        verify(mediaUpDownloaderManager).getMediaUpDownloaderByName("cloud");
        verify(mediaUpDownloader).isDownloadSupported();
        verify(mediaValidator).validateMediaName("private-video.mp4");
        verify(mediaService).getMediaByName(1L, 2L, "private-video.mp4");
        verify(mediaService, never()).isAccessToOwnerOnlyByMediaId(media.getId());
        verify(validMediaCondition, never()).test(any());
        verify(eventHandlerManager, times(2)).handleEvent(eventCaptor.capture());
        verify(fileSystemManager).getMediaFilePath(
            MediaType.VIDEO.getFolder(),
            "private-video.mp4"
        );
        verify(requestArguments).getAsyncContext();
        verify(requestArguments).getMethod();
        verify(requestArguments).getRequest();
        verify(asyncContext).getResponse();
        verify(requestArguments).getHeader("Range");
        verify(inputStreamLoader).load(mediaFilePath.toString());
        verify(response).setContentType("video/mp4");
        verify(response).setHeader("accept-ranges", "bytes");
        verify(response).getOutputStream();
        verify(response).setStatus(200);
        verify(resourceDownloadManager).drainAsync(
            any(InputStream.class),
            any(OutputStream.class),
            any(EzyResultCallback.class)
        );
        verify(asyncContext).complete();

        Asserts.assertEquals(eventCaptor.getValue().getMedia(), media);
        Asserts.assertEquals(eventCaptor.getValue().getByAdminId(), 1L);
        Asserts.assertEquals(eventCaptor.getValue().getByUserId(), 2L);
        Asserts.assertEquals(
            outputStream.asString(),
            "video-content"
        );

        InOrder inOrder = inOrder(
            mediaValidator,
            mediaService,
            validMediaCondition,
            eventHandlerManager,
            fileSystemManager,
            requestArguments,
            inputStreamLoader,
            resourceDownloadManager,
            asyncContext
        );
        inOrder.verify(mediaValidator).validateMediaName("private-video.mp4");
        inOrder.verify(mediaService).getMediaByName(1L, 2L, "private-video.mp4");
        inOrder.verify(eventHandlerManager, times(2)).handleEvent(any(MediaDownloadEvent.class));
        inOrder.verify(fileSystemManager).getMediaFilePath(
            MediaType.VIDEO.getFolder(),
            "private-video.mp4"
        );
        inOrder.verify(requestArguments).getAsyncContext();
        inOrder.verify(requestArguments).getMethod();
        inOrder.verify(requestArguments).getRequest();
        inOrder.verify(requestArguments).getHeader("Range");
        inOrder.verify(inputStreamLoader).load(mediaFilePath.toString());
        inOrder.verify(resourceDownloadManager).drainAsync(
            any(InputStream.class),
            any(OutputStream.class),
            any(EzyResultCallback.class)
        );
        inOrder.verify(asyncContext).complete();

        verifyNoMoreInteractions(
            requestArguments,
            asyncContext,
            response,
            mediaUpDownloader,
            validMediaCondition
        );
    }

    @SuppressWarnings("unchecked")
    @Test
    public void isAccessibleMediaWhenMediaNullTest() {
        // given
        Predicate<MediaModel> validMediaCondition = mock(Predicate.class);

        // when
        boolean actual = instance.isAccessibleMedia(
            0L,
            1L,
            null,
            true,
            validMediaCondition
        );

        // then
        Asserts.assertFalse(actual);
        verifyNoMoreInteractions(mediaService, validMediaCondition);
    }

    @SuppressWarnings("unchecked")
    @Test
    public void isAccessibleNotNullMediaWhenOwnerTest() {
        // given
        Predicate<MediaModel> validMediaCondition = mock(Predicate.class);
        MediaModel media = MediaModel.builder()
            .id(960L)
            .publicMedia(false)
            .ownerUserId(1L)
            .build();

        // when
        boolean actual = instance.isAccessibleNotNullMedia(
            0L,
            1L,
            media,
            false,
            validMediaCondition
        );

        // then
        Asserts.assertTrue(actual);
        verifyNoMoreInteractions(mediaService, validMediaCondition);
    }

    @SuppressWarnings("unchecked")
    @Test
    public void isAccessibleNotNullMediaWhenPublicAndConditionPassesTest() {
        // given
        Predicate<MediaModel> validMediaCondition = mock(Predicate.class);
        MediaModel media = MediaModel.builder()
            .id(961L)
            .publicMedia(true)
            .ownerUserId(200L)
            .build();
        when(mediaService.isAccessToOwnerOnlyByMediaId(961L))
            .thenReturn(false);
        when(validMediaCondition.test(media)).thenReturn(true);

        // when
        boolean actual = instance.isAccessibleNotNullMedia(
            0L,
            1L,
            media,
            false,
            validMediaCondition
        );

        // then
        Asserts.assertTrue(actual);
        verify(mediaService).isAccessToOwnerOnlyByMediaId(961L);
        verify(validMediaCondition).test(media);
        verifyNoMoreInteractions(mediaService, validMediaCondition);
    }

    @SuppressWarnings("unchecked")
    @Test
    public void isAccessibleMediaWhenPrivateNotExposedAndNotOwnerTest() {
        // given
        Predicate<MediaModel> validMediaCondition = mock(Predicate.class);
        MediaModel media = MediaModel.builder()
            .id(950L)
            .publicMedia(false)
            .ownerUserId(200L)
            .build();

        // when
        boolean actual = instance.isAccessibleMedia(
            0L,
            1L,
            media,
            false,
            validMediaCondition
        );

        // then
        Asserts.assertFalse(actual);
        verifyNoMoreInteractions(mediaService, validMediaCondition);
    }

    @SuppressWarnings("unchecked")
    @Test
    public void isAccessibleMediaWhenPrivateExposedAndNotOwnerTest() {
        // given
        Predicate<MediaModel> validMediaCondition = mock(Predicate.class);
        MediaModel media = MediaModel.builder()
            .id(956L)
            .publicMedia(false)
            .ownerUserId(200L)
            .build();
        when(mediaService.isAccessToOwnerOnlyByMediaId(media.getId()))
            .thenReturn(false);
        when(validMediaCondition.test(media)).thenReturn(true);

        // when
        boolean actual = instance.isAccessibleMedia(
            1L,
            0L,
            media,
            true,
            validMediaCondition
        );

        // then
        Asserts.assertTrue(actual);
        verify(mediaService).isAccessToOwnerOnlyByMediaId(media.getId());
        verify(validMediaCondition).test(media);
        verifyNoMoreInteractions(mediaService, validMediaCondition);
    }

    @SuppressWarnings("unchecked")
    @Test
    public void isAccessibleMediaWhenPrivateAndOwnerShouldSkipConditionTest() {
        // given
        Predicate<MediaModel> validMediaCondition = mock(Predicate.class);
        MediaModel media = MediaModel.builder()
            .id(957L)
            .publicMedia(false)
            .ownerUserId(200L)
            .build();

        // when
        boolean actual = instance.isAccessibleMedia(
            0L,
            200L,
            media,
            false,
            validMediaCondition
        );

        // then
        Asserts.assertTrue(actual);
        verifyNoMoreInteractions(mediaService, validMediaCondition);
    }

    @SuppressWarnings("unchecked")
    @Test
    public void isAccessibleMediaWhenNotAccessToOwnerOnlyTest() {
        // given
        Predicate<MediaModel> validMediaCondition = mock(Predicate.class);
        MediaModel media = MediaModel.builder()
            .id(951L)
            .publicMedia(true)
            .ownerUserId(200L)
            .build();
        when(mediaService.isAccessToOwnerOnlyByMediaId(media.getId()))
            .thenReturn(false);
        when(validMediaCondition.test(media)).thenReturn(true);

        // when
        boolean actual = instance.isAccessibleMedia(
            0L,
            999L,
            media,
            false,
            validMediaCondition
        );

        // then
        Asserts.assertTrue(actual);
        verify(mediaService).isAccessToOwnerOnlyByMediaId(media.getId());
        verify(validMediaCondition).test(media);
        verifyNoMoreInteractions(mediaService, validMediaCondition);
    }

    @SuppressWarnings("unchecked")
    @Test
    public void isAccessibleMediaWhenPublicAndConditionFailsTest() {
        // given
        Predicate<MediaModel> validMediaCondition = mock(Predicate.class);
        MediaModel media = MediaModel.builder()
            .id(958L)
            .publicMedia(true)
            .ownerUserId(200L)
            .build();
        when(mediaService.isAccessToOwnerOnlyByMediaId(media.getId()))
            .thenReturn(false);
        when(validMediaCondition.test(media)).thenReturn(false);

        // when
        boolean actual = instance.isAccessibleMedia(
            0L,
            999L,
            media,
            false,
            validMediaCondition
        );

        // then
        Asserts.assertFalse(actual);
        verify(mediaService).isAccessToOwnerOnlyByMediaId(media.getId());
        verify(validMediaCondition).test(media);
        verifyNoMoreInteractions(mediaService, validMediaCondition);
    }

    @SuppressWarnings("unchecked")
    @Test
    public void isAccessibleMediaWhenAccessToOwnerOnlyAndUserIsOwnerTest() {
        // given
        Predicate<MediaModel> validMediaCondition = mock(Predicate.class);
        MediaModel media = MediaModel.builder()
            .id(952L)
            .publicMedia(true)
            .ownerUserId(200L)
            .ownerAdminId(300L)
            .build();

        // when
        boolean actual = instance.isAccessibleMedia(
            0L,
            200L,
            media,
            false,
            validMediaCondition
        );

        // then
        Asserts.assertTrue(actual);
        verifyNoMoreInteractions(mediaService, validMediaCondition);
    }

    @SuppressWarnings("unchecked")
    @Test
    public void isAccessibleMediaWhenAccessToOwnerOnlyAndAdminIsOwnerTest() {
        // given
        Predicate<MediaModel> validMediaCondition = mock(Predicate.class);
        MediaModel media = MediaModel.builder()
            .id(953L)
            .publicMedia(true)
            .ownerUserId(200L)
            .ownerAdminId(300L)
            .build();

        // when
        boolean actual = instance.isAccessibleMedia(
            300L,
            0L,
            media,
            false,
            validMediaCondition
        );

        // then
        Asserts.assertTrue(actual);
        verifyNoMoreInteractions(mediaService, validMediaCondition);
    }

    @SuppressWarnings("unchecked")
    @Test
    public void isAccessibleMediaWhenAccessToOwnerOnlyAndNeitherUserNorAdminIsOwnerTest() {
        // given
        Predicate<MediaModel> validMediaCondition = mock(Predicate.class);
        MediaModel media = MediaModel.builder()
            .id(954L)
            .publicMedia(true)
            .ownerUserId(200L)
            .ownerAdminId(300L)
            .build();
        when(mediaService.isAccessToOwnerOnlyByMediaId(media.getId()))
            .thenReturn(true);

        // when
        boolean actual = instance.isAccessibleMedia(
            999L,
            888L,
            media,
            false,
            validMediaCondition
        );

        // then
        Asserts.assertFalse(actual);
        verify(mediaService).isAccessToOwnerOnlyByMediaId(media.getId());
        verifyNoMoreInteractions(mediaService, validMediaCondition);
    }

    @SuppressWarnings("unchecked")
    @Test
    public void isAccessibleMediaWhenAccessToOwnerOnlyAndAnonymousTest() {
        // given
        Predicate<MediaModel> validMediaCondition = mock(Predicate.class);
        MediaModel media = MediaModel.builder()
            .id(955L)
            .publicMedia(true)
            .build();
        when(mediaService.isAccessToOwnerOnlyByMediaId(media.getId()))
            .thenReturn(true);

        // when
        boolean actual = instance.isAccessibleMedia(
            0L,
            0L,
            media,
            false,
            validMediaCondition
        );

        // then
        Asserts.assertFalse(actual);
        verify(mediaService).isAccessToOwnerOnlyByMediaId(media.getId());
        verifyNoMoreInteractions(mediaService, validMediaCondition);
    }

    @SuppressWarnings("unchecked")
    @Test
    public void isManageableMediaWhenMediaNullTest() {
        // given
        Predicate<MediaModel> validMediaCondition = mock(Predicate.class);

        // when
        boolean actual = instance.isManageableMedia(null, validMediaCondition);

        // then
        Asserts.assertFalse(actual);
        verifyNoMoreInteractions(mediaService, validMediaCondition);
    }

    @SuppressWarnings("unchecked")
    @Test
    public void isManageableMediaShouldNotGrantPublicMediaTest() {
        // given
        Predicate<MediaModel> validMediaCondition = mock(Predicate.class);
        MediaModel media = MediaModel.builder()
            .id(959L)
            .publicMedia(true)
            .ownerUserId(200L)
            .build();
        when(validMediaCondition.test(media)).thenReturn(false);

        // when
        boolean actual = instance.isManageableMedia(media, validMediaCondition);

        // then
        Asserts.assertFalse(actual);
        verify(validMediaCondition).test(media);
        verifyNoMoreInteractions(mediaService, validMediaCondition);
    }

    @Test
    public void getMediaDetailsByIdTest() {
        // given
        @SuppressWarnings("unchecked")
        Predicate<MediaModel> validMediaCondition = mock(Predicate.class);
        MediaUpDownloader mediaUpDownloader = mock(MediaUpDownloader.class);
        MediaModel media = MediaModel.builder()
            .id(905L)
            .name("video-detail.mp4")
            .originalName("video-detail-original.mp4")
            .uploadFrom("ADMIN")
            .type(MediaType.VIDEO)
            .mimeType("video/mp4")
            .ownerAdminId(11L)
            .ownerUserId(22L)
            .title("detail title")
            .caption("detail caption")
            .alternativeText("detail alt")
            .description("detail description")
            .publicMedia(true)
            .status("ACTIVE")
            .createdAt(100L)
            .updatedAt(200L)
            .build();
        when(mediaService.getMediaById(905L)).thenReturn(media);
        when(validMediaCondition.test(media)).thenReturn(true);
        when(settingService.getMediaUpDownloaderName()).thenReturn("cloud");
        when(mediaUpDownloaderManager.getMediaUpDownloaderByName("cloud"))
            .thenReturn(mediaUpDownloader);
        when(mediaUpDownloader.getMediaDetails(1L, 2L, media)).thenReturn(null);
        when(eventHandlerManager.handleEvent(any(GetMediaDetailsEvent.class)))
            .thenReturn(null);
        when(mediaService.getMediaFileLengthOrNegative(
            MediaType.VIDEO,
            "video-detail.mp4"
        )).thenReturn(321L);
        when(mediaService.isAccessToOwnerOnlyByMediaId(media.getId()))
            .thenReturn(true);

        // when
        MediaDetailsModel actual = instance.getMediaDetailsById(
            1L,
            2L,
            905L,
            validMediaCondition
        );

        // then
        verify(mediaService).getMediaById(905L);
        verify(validMediaCondition).test(media);
        verify(settingService).getMediaUpDownloaderName();
        verify(mediaUpDownloaderManager).getMediaUpDownloaderByName("cloud");
        verify(mediaUpDownloader).getMediaDetails(1L, 2L, media);
        verify(eventHandlerManager, times(2)).handleEvent(any());
        verify(mediaService).getMediaFileLengthOrNegative(
            MediaType.VIDEO,
            "video-detail.mp4"
        );
        verify(mediaService).isPaymentRequiredByMediaId(media.getId());
        verify(mediaService).isAccessToOwnerOnlyByMediaId(media.getId());

        Asserts.assertEquals(actual.getId(), 905L);
        Asserts.assertEquals(actual.getName(), "video-detail.mp4");
        Asserts.assertEquals(
            actual.getOriginalName(),
            "video-detail-original.mp4"
        );
        Asserts.assertEquals(actual.getUploadFrom(), "ADMIN");
        Asserts.assertEquals(actual.getType(), "VIDEO");
        Asserts.assertEquals(actual.getMimeType(), "video/mp4");
        Asserts.assertEquals(actual.getOwnerAdminId(), 11L);
        Asserts.assertEquals(actual.getOwnerUserId(), 22L);
        Asserts.assertEquals(actual.getTitle(), "detail title");
        Asserts.assertEquals(actual.getCaption(), "detail caption");
        Asserts.assertEquals(actual.getAlternativeText(), "detail alt");
        Asserts.assertEquals(actual.getDescription(), "detail description");
        Asserts.assertTrue(actual.isPublicMedia());
        Asserts.assertTrue(actual.isAccessToOwnerOnly());
        Asserts.assertEquals(actual.getStatus(), "ACTIVE");
        Asserts.assertEquals(actual.getCreatedAt(), 100L);
        Asserts.assertEquals(actual.getUpdatedAt(), 200L);
        Asserts.assertEquals(actual.getSize(), 321L);
        Asserts.assertEquals(actual.getWidth(), 0L);
        Asserts.assertEquals(actual.getHeight(), 0L);

        InOrder inOrder = inOrder(
            mediaService,
            validMediaCondition,
            settingService,
            mediaUpDownloaderManager,
            mediaUpDownloader,
            eventHandlerManager
        );
        inOrder.verify(mediaService).getMediaById(905L);
        inOrder.verify(validMediaCondition).test(media);
        inOrder.verify(settingService).getMediaUpDownloaderName();
        inOrder.verify(mediaUpDownloaderManager).getMediaUpDownloaderByName("cloud");
        inOrder.verify(mediaUpDownloader).getMediaDetails(1L, 2L, media);
        inOrder.verify(eventHandlerManager).handleEvent(any(GetMediaDetailsEvent.class));
        inOrder.verify(mediaService).getMediaFileLengthOrNegative(
            MediaType.VIDEO,
            "video-detail.mp4"
        );
        verify(mediaService).getOriginalSizeFileNameByMediaId(media.getId());
        verify(mediaService).isPaymentRequiredByMediaId(media.getId());
        verify(mediaService).isAccessToOwnerOnlyByMediaId(media.getId());

        verifyNoMoreInteractions(validMediaCondition, mediaUpDownloader);
    }

    @Test
    public void getMediaDetailsByNameTest() {
        // given
        @SuppressWarnings("unchecked")
        Predicate<MediaModel> validMediaCondition = mock(Predicate.class);
        MediaUpDownloader mediaUpDownloader = mock(MediaUpDownloader.class);
        MediaModel media = MediaModel.builder()
            .id(906L)
            .name("audio-detail.mp3")
            .originalName("audio-detail-original.mp3")
            .uploadFrom("USER")
            .type(MediaType.AUDIO)
            .mimeType("audio/mpeg")
            .ownerAdminId(33L)
            .ownerUserId(44L)
            .title("audio title")
            .caption("audio caption")
            .alternativeText("audio alt")
            .description("audio description")
            .publicMedia(false)
            .status("ACTIVE")
            .createdAt(300L)
            .updatedAt(400L)
            .build();
        when(mediaService.getMediaByName(1L, 2L, "audio-detail.mp3"))
            .thenReturn(media);
        when(validMediaCondition.test(media)).thenReturn(true);
        when(settingService.getMediaUpDownloaderName()).thenReturn("cloud");
        when(mediaUpDownloaderManager.getMediaUpDownloaderByName("cloud"))
            .thenReturn(mediaUpDownloader);
        when(mediaUpDownloader.getMediaDetails(1L, 2L, media)).thenReturn(null);
        when(eventHandlerManager.handleEvent(any(GetMediaDetailsEvent.class)))
            .thenReturn(null);
        when(mediaService.getMediaFileLengthOrNegative(
            MediaType.AUDIO,
            "audio-detail.mp3"
        )).thenReturn(654L);

        // when
        MediaDetailsModel actual = instance.getMediaDetailsByName(
            1L,
            2L,
            "audio-detail.mp3",
            validMediaCondition
        );

        // then
        verify(mediaService).getMediaByName(1L, 2L, "audio-detail.mp3");
        verify(validMediaCondition).test(media);
        verify(settingService).getMediaUpDownloaderName();
        verify(mediaUpDownloaderManager).getMediaUpDownloaderByName("cloud");
        verify(mediaUpDownloader).getMediaDetails(1L, 2L, media);
        verify(eventHandlerManager, times(2)).handleEvent(any());
        verify(mediaService).getMediaFileLengthOrNegative(
            MediaType.AUDIO,
            "audio-detail.mp3"
        );

        Asserts.assertEquals(actual.getId(), 906L);
        Asserts.assertEquals(actual.getName(), "audio-detail.mp3");
        Asserts.assertEquals(
            actual.getOriginalName(),
            "audio-detail-original.mp3"
        );
        Asserts.assertEquals(actual.getUploadFrom(), "USER");
        Asserts.assertEquals(actual.getType(), "AUDIO");
        Asserts.assertEquals(actual.getMimeType(), "audio/mpeg");
        Asserts.assertEquals(actual.getOwnerAdminId(), 33L);
        Asserts.assertEquals(actual.getOwnerUserId(), 44L);
        Asserts.assertEquals(actual.getTitle(), "audio title");
        Asserts.assertEquals(actual.getCaption(), "audio caption");
        Asserts.assertEquals(actual.getAlternativeText(), "audio alt");
        Asserts.assertEquals(actual.getDescription(), "audio description");
        Asserts.assertTrue(!actual.isPublicMedia());
        Asserts.assertEquals(actual.getStatus(), "ACTIVE");
        Asserts.assertEquals(actual.getCreatedAt(), 300L);
        Asserts.assertEquals(actual.getUpdatedAt(), 400L);
        Asserts.assertEquals(actual.getSize(), 654L);
        Asserts.assertEquals(actual.getWidth(), 0L);
        Asserts.assertEquals(actual.getHeight(), 0L);

        InOrder inOrder = inOrder(
            mediaService,
            validMediaCondition,
            settingService,
            mediaUpDownloaderManager,
            mediaUpDownloader,
            eventHandlerManager
        );
        inOrder.verify(mediaService).getMediaByName(1L, 2L, "audio-detail.mp3");
        inOrder.verify(validMediaCondition).test(media);
        inOrder.verify(settingService).getMediaUpDownloaderName();
        inOrder.verify(mediaUpDownloaderManager).getMediaUpDownloaderByName("cloud");
        inOrder.verify(mediaUpDownloader).getMediaDetails(1L, 2L, media);
        inOrder.verify(eventHandlerManager).handleEvent(any(GetMediaDetailsEvent.class));
        inOrder.verify(mediaService).getMediaFileLengthOrNegative(
            MediaType.AUDIO,
            "audio-detail.mp3"
        );
        verify(mediaService).getOriginalSizeFileNameByMediaId(media.getId());
        verify(mediaService).isPaymentRequiredByMediaId(media.getId());
        verify(mediaService).isAccessToOwnerOnlyByMediaId(media.getId());

        verifyNoMoreInteractions(validMediaCondition, mediaUpDownloader);
    }

    @Test
    public void getMediaDetailsTest() throws Exception {
        // given
        MediaModel media = MediaModel.builder()
            .id(907L)
            .name("poster-image.png")
            .originalName("poster-image-original.png")
            .uploadFrom("ADMIN")
            .type(MediaType.IMAGE)
            .mimeType("image/png")
            .ownerAdminId(55L)
            .ownerUserId(66L)
            .title("poster title")
            .caption("poster caption")
            .alternativeText("poster alt")
            .description("poster description")
            .publicMedia(true)
            .status("ACTIVE")
            .createdAt(500L)
            .updatedAt(600L)
            .build();
        File mediaFilePath = File.createTempFile("media-details-", ".png");
        mediaFilePath.deleteOnExit();
        when(mediaService.getMediaImageSizeOrNull(
            "poster-image.png",
            MediaType.IMAGE
        )).thenReturn(null);
        when(eventHandlerManager.handleEvent(any(GetMediaFilePathEvent.class)))
            .thenReturn(mediaFilePath);
        when(mediaService.getMediaImageSizeOrDefault(mediaFilePath))
            .thenReturn(new org.youngmonkeys.ezyplatform.data.ImageSize(
                800,
                600,
                1234L
            ));

        // when
        MediaDetailsModel actual = instance.getMediaDetails(media);

        // then
        ArgumentCaptor<GetMediaFilePathEvent> eventCaptor =
            ArgumentCaptor.forClass(GetMediaFilePathEvent.class);

        verify(mediaService).getMediaImageSizeOrNull(
            "poster-image.png",
            MediaType.IMAGE
        );
        verify(eventHandlerManager).handleEvent(eventCaptor.capture());
        verify(mediaService).getMediaImageSizeOrDefault(mediaFilePath);
        verify(mediaService).getOriginalSizeFileNameByMediaId(media.getId());
        verify(mediaService).isAccessToOwnerOnlyByMediaId(media.getId());

        Asserts.assertEquals(eventCaptor.getValue().getMedia(), media);
        Asserts.assertEquals(actual.getId(), 907L);
        Asserts.assertEquals(actual.getName(), "poster-image.png");
        Asserts.assertEquals(
            actual.getOriginalName(),
            "poster-image-original.png"
        );
        Asserts.assertEquals(actual.getUploadFrom(), "ADMIN");
        Asserts.assertEquals(actual.getType(), "IMAGE");
        Asserts.assertEquals(actual.getMimeType(), "image/png");
        Asserts.assertEquals(actual.getOwnerAdminId(), 55L);
        Asserts.assertEquals(actual.getOwnerUserId(), 66L);
        Asserts.assertEquals(actual.getTitle(), "poster title");
        Asserts.assertEquals(actual.getCaption(), "poster caption");
        Asserts.assertEquals(actual.getAlternativeText(), "poster alt");
        Asserts.assertEquals(actual.getDescription(), "poster description");
        Asserts.assertTrue(actual.isPublicMedia());
        Asserts.assertTrue(!actual.isAccessToOwnerOnly());
        Asserts.assertEquals(actual.getStatus(), "ACTIVE");
        Asserts.assertEquals(actual.getCreatedAt(), 500L);
        Asserts.assertEquals(actual.getUpdatedAt(), 600L);
        Asserts.assertEquals(actual.getWidth(), 800L);
        Asserts.assertEquals(actual.getHeight(), 600L);
        Asserts.assertEquals(actual.getSize(), 1234L);

        InOrder inOrder = inOrder(mediaService, eventHandlerManager);
        inOrder.verify(mediaService).getMediaImageSizeOrNull(
            "poster-image.png",
            MediaType.IMAGE
        );
        inOrder.verify(eventHandlerManager).handleEvent(any(GetMediaFilePathEvent.class));
        inOrder.verify(mediaService).getMediaImageSizeOrDefault(mediaFilePath);
        verify(mediaService).isPaymentRequiredByMediaId(media.getId());
        verify(mediaService).isAccessToOwnerOnlyByMediaId(media.getId());
    }

    @Test
    public void getMediaDetailsCustomMediaTypeReadsSizeFromCustomFolderTest()
        throws Exception {
        // given
        MediaModel media = MediaModel.builder()
            .id(908L)
            .name("home-banner.png")
            .uploadFrom("ADMIN")
            .type(MediaType.FILE)
            .typeText("BANNER")
            .mimeType("image/png")
            .build();
        File mediaFilePath = File.createTempFile("media-details-banner-", ".png");
        mediaFilePath.deleteOnExit();
        Files.write(mediaFilePath.toPath(), new byte[] {1, 2, 3, 4, 5});
        when(fileSystemManager.getMediaFilePath("banners", "home-banner.png"))
            .thenReturn(mediaFilePath);

        // when
        MediaDetailsModel actual = instance.getMediaDetails(media);

        // then
        Asserts.assertEquals(actual.getType(), "BANNER");
        Asserts.assertEquals(actual.getSize(), 5L);
        Asserts.assertEquals(actual.getWidth(), 0L);
        Asserts.assertEquals(actual.getHeight(), 0L);

        verify(fileSystemManager).getMediaFilePath("banners", "home-banner.png");
        verify(mediaService, never()).getMediaFileLengthOrNegative(
            any(MediaType.class),
            any(String.class)
        );
        verify(mediaService).getOriginalSizeFileNameByMediaId(media.getId());
        verify(mediaService).isPaymentRequiredByMediaId(media.getId());
        verify(mediaService).isAccessToOwnerOnlyByMediaId(media.getId());
    }

    @Test
    public void getMediaDetailsCustomMediaTypeFileNotFoundFallbackToEventTest() {
        // given
        MediaModel media = MediaModel.builder()
            .id(909L)
            .name("missing-banner.png")
            .uploadFrom("ADMIN")
            .type(MediaType.FILE)
            .typeText("BANNER")
            .mimeType("image/png")
            .build();
        File notExistsFilePath = new File(
            "target/not-exists-banners",
            "missing-banner.png"
        );
        File eventFilePath = new File("target/event-banner.png");
        when(fileSystemManager.getMediaFilePath("banners", "missing-banner.png"))
            .thenReturn(notExistsFilePath);
        when(eventHandlerManager.handleEvent(any(GetMediaFilePathEvent.class)))
            .thenReturn(eventFilePath);
        when(mediaService.getMediaFileLengthOrZero(eventFilePath))
            .thenReturn(77L);

        // when
        MediaDetailsModel actual = instance.getMediaDetails(media);

        // then
        Asserts.assertEquals(actual.getSize(), 77L);

        verify(fileSystemManager).getMediaFilePath("banners", "missing-banner.png");
        verify(eventHandlerManager).handleEvent(any(GetMediaFilePathEvent.class));
        verify(mediaService).getMediaFileLengthOrZero(eventFilePath);
        verify(mediaService).getOriginalSizeFileNameByMediaId(media.getId());
        verify(mediaService).isPaymentRequiredByMediaId(media.getId());
        verify(mediaService).isAccessToOwnerOnlyByMediaId(media.getId());
    }

    @Test
    public void getMediaReplacedFileHistoryTest() {
        // given
        PaginationDataMetaRepository paginationDataMetaRepository =
            mock(PaginationDataMetaRepository.class);
        DefaultEntityToModelConverter entityToModelConverter =
            mock(DefaultEntityToModelConverter.class);
        PaginationDataMetaService realPaginationDataMetaService =
            new PaginationDataMetaService(
                paginationDataMetaRepository,
                entityToModelConverter,
                dataMetaPaginationParameterConverter
            );
        MediaControllerService localInstance = new MediaControllerService(
            httpClient,
            eventHandlerManager,
            fileSystemManager,
            inputStreamLoader,
            mediaUpDownloaderManager,
            objectMapper,
            resourceDownloadManager,
            singletonFactory,
            mediaService,
            mediaFileService,
            realPaginationDataMetaService,
            paginationMediaService,
            settingService,
            commonValidator,
            mediaValidator,
            dataMetaPaginationParameterConverter,
            mediaPaginationParameterConverter,
            modelToResponseConverter,
            requestToModelConverter
        );
        @SuppressWarnings("unchecked")
        Predicate<MediaModel> validMediaCondition = mock(Predicate.class);
        MediaModel media = MediaModel.builder()
            .id(915L)
            .name("history-media.png")
            .build();
        org.youngmonkeys.ezyplatform.entity.DataMeta dataMetaEntity =
            mock(org.youngmonkeys.ezyplatform.entity.DataMeta.class);
        DataMetaModel dataMetaModel = DataMetaModel.builder()
            .id(1L)
            .dataType(TABLE_NAME_MEDIA)
            .dataId(915L)
            .metaKey(META_KEY_REPLACED_FILE_NAME)
            .metaTextValue("replaced-history.png")
            .build();
        ReplacedMediaFileResponse historyResponse =
            ReplacedMediaFileResponse.builder()
                .id(1L)
                .mediaId(915L)
                .fileName("replaced-history.png")
                .build();

        when(mediaService.getMediaById(915L)).thenReturn(media);
        when(validMediaCondition.test(media)).thenReturn(true);
        when(
            paginationDataMetaRepository.findNextElements(
                any(),
                any(),
                eq(21)
            )
        ).thenReturn(Collections.singletonList(dataMetaEntity));
        when(paginationDataMetaRepository.findSettingValue(any(String.class)))
            .thenReturn(null);
        when(
            paginationDataMetaRepository.findFirstElements(
                any(),
                eq(1_000_000),
                eq(1)
            )
        ).thenReturn(Collections.emptyList());
        when(paginationDataMetaRepository.countElements(any())).thenReturn(1L);
        when(entityToModelConverter.toModel(dataMetaEntity))
            .thenReturn(dataMetaModel);
        when(
            dataMetaPaginationParameterConverter.serialize(
                any(String.class),
                eq(dataMetaModel)
            )
        ).thenReturn("history-page-token");
        when(modelToResponseConverter.toResponse(dataMetaModel))
            .thenReturn(historyResponse);

        // when: fetching the replaced-file history of a specific media
        PaginationModel<ReplacedMediaFileResponse> actual = localInstance
            .getMediaReplacedFileHistory(
                915L,
                validMediaCondition,
                null,
                null,
                null,
                false,
                20
            );

        // then: the query must be scoped to only this media's history
        // records, not every media's replaced-file records
        ArgumentCaptor<org.youngmonkeys.ezyplatform.pagination.DataMetaFilter>
            filterCaptor = ArgumentCaptor.forClass(
                org.youngmonkeys.ezyplatform.pagination.DataMetaFilter.class
            );
        verify(mediaService).getMediaById(915L);
        verify(validMediaCondition).test(media);
        verify(paginationDataMetaRepository).findNextElements(
            filterCaptor.capture(),
            any(),
            eq(21)
        );
        verify(paginationDataMetaRepository).findSettingValue(any(String.class));
        verify(paginationDataMetaRepository).findFirstElements(
            any(),
            eq(1_000_000),
            eq(1)
        );
        verify(paginationDataMetaRepository).countElements(any());
        verify(entityToModelConverter).toModel(dataMetaEntity);
        verify(modelToResponseConverter).toResponse(dataMetaModel);

        DefaultDataMetaFilter usedFilter =
            (DefaultDataMetaFilter) filterCaptor.getValue();
        Asserts.assertEquals(usedFilter.dataType, TABLE_NAME_MEDIA);
        Asserts.assertEquals(usedFilter.dataId, 915L);
        Asserts.assertEquals(usedFilter.metaKey, META_KEY_REPLACED_FILE_NAME);

        Asserts.assertEquals(actual.getItems().size(), 1);
        Asserts.assertEquals(actual.getItems().get(0), historyResponse);
        Asserts.assertEquals(actual.getCount(), 1);
        Asserts.assertEquals(actual.getTotal(), 1L);

        verifyNoMoreInteractions(validMediaCondition);
    }

    @Test
    public void getMediaReplacedFileHistoryMediaNotFoundTest() {
        // given: no such media exists
        @SuppressWarnings("unchecked")
        Predicate<MediaModel> validMediaCondition = mock(Predicate.class);
        when(mediaService.getMediaById(916L)).thenReturn(null);

        // when: requesting the replace history of a non-existent media
        Throwable e = Asserts.assertThrows(() ->
            instance.getMediaReplacedFileHistory(
                916L,
                validMediaCondition,
                null,
                null,
                null,
                false,
                20
            )
        );

        // then: no history must be exposed for a media that does not exist
        Asserts.assertEqualsType(e, MediaNotFoundException.class);
        verify(mediaService).getMediaById(916L);
        verifyNoMoreInteractions(validMediaCondition);
    }

    @Test
    public void getMediaListTest() {
        // given
        MediaFilter filter = mock(MediaFilter.class);
        PaginationMediaRepository paginationMediaRepository =
            mock(PaginationMediaRepository.class);
        DefaultEntityToModelConverter entityToModelConverter =
            mock(DefaultEntityToModelConverter.class);
        PaginationMediaService realPaginationMediaService =
            new PaginationMediaService(
                paginationMediaRepository,
                entityToModelConverter,
                mediaPaginationParameterConverter
            );
        MediaControllerService localInstance = new MediaControllerService(
            httpClient,
            eventHandlerManager,
            fileSystemManager,
            inputStreamLoader,
            mediaUpDownloaderManager,
            objectMapper,
            resourceDownloadManager,
            singletonFactory,
            mediaService,
            mediaFileService,
            paginationDataMetaService,
            realPaginationMediaService,
            settingService,
            commonValidator,
            mediaValidator,
            dataMetaPaginationParameterConverter,
            mediaPaginationParameterConverter,
            modelToResponseConverter,
            requestToModelConverter
        );
        org.youngmonkeys.ezyplatform.entity.Media mediaEntity =
            mock(org.youngmonkeys.ezyplatform.entity.Media.class);
        MediaModel mediaModel = MediaModel.builder()
            .id(908L)
            .name("pagination-media.png")
            .build();
        MediaResponse mediaResponse = MediaResponse.builder()
            .id(908L)
            .name("pagination-media.png")
            .build();
        PaginationModel<MediaModel> paginationModel =
            PaginationModel.<MediaModel>builder()
                .items(java.util.Collections.singletonList(mediaModel))
                .count(1)
                .total(1L)
                .timestamp(123L)
                .pageToken(PaginationModel.PageToken.builder().build())
                .continuation(PaginationModel.Continuation.builder().build())
                .build();

        when(
            paginationMediaRepository.findNextElements(
                eq(filter),
                any(),
                eq(21)
            )
        ).thenReturn(java.util.Collections.singletonList(mediaEntity));
        when(paginationMediaRepository.findSettingValue(any(String.class)))
            .thenReturn(null);
        when(
            paginationMediaRepository.findFirstElements(
                eq(filter),
                eq(1_000_000),
                eq(1)
            )
        ).thenReturn(java.util.Collections.emptyList());
        when(paginationMediaRepository.countElements(filter)).thenReturn(1L);
        when(entityToModelConverter.toModel(mediaEntity)).thenReturn(mediaModel);
        when(mediaPaginationParameterConverter.serialize(any(String.class), eq(mediaModel)))
            .thenReturn("page-token");
        when(modelToResponseConverter.toResponse(mediaModel))
            .thenReturn(mediaResponse);

        // when
        PaginationModel<MediaResponse> actual = localInstance.getMediaList(
            filter,
            null,
            null,
            null,
            false,
            20
        );

        // then
        verify(commonValidator).validatePageSize(20);
        verify(paginationMediaRepository).findNextElements(
            eq(filter),
            any(),
            eq(21)
        );
        verify(paginationMediaRepository).findSettingValue(any(String.class));
        verify(paginationMediaRepository).findFirstElements(
            eq(filter),
            eq(1_000_000),
            eq(1)
        );
        verify(paginationMediaRepository).countElements(filter);
        verify(entityToModelConverter).toModel(mediaEntity);
        verify(modelToResponseConverter).toResponse(mediaModel);

        Asserts.assertEquals(actual.getItems().size(), 1);
        Asserts.assertEquals(actual.getItems().get(0), mediaResponse);
        Asserts.assertEquals(actual.getCount(), 1);
        Asserts.assertEquals(actual.getTotal(), 1L);
        Asserts.assertTrue(actual.getTimestamp() > 0);

        InOrder inOrder = inOrder(
            commonValidator,
            modelToResponseConverter
        );
        inOrder.verify(commonValidator).validatePageSize(20);
        inOrder.verify(modelToResponseConverter).toResponse(mediaModel);
    }

    @Test
    public void addMediaFromUrlRequestTest() {
        // given
        AddMediaFromUrlRequest request = new AddMediaFromUrlRequest();
        request.setType(MediaType.IMAGE);
        request.setUrl("https://cdn.example.com/banner.png");
        AddMediaModel addMediaModel = AddMediaModel.builder()
            .ownerAdminId(111L)
            .ownerUserId(222L)
            .fileName("banner-generated.png")
            .build();
        MediaModel media = MediaModel.builder()
            .id(909L)
            .name("banner-generated.png")
            .build();
        when(mediaService.generateMediaFileName(
            "https://cdn.example.com/banner.png",
            "image"
        )).thenReturn("banner-generated.png");
        when(mediaService.containsMedia((String) null)).thenReturn(false);
        when(requestToModelConverter.toModel(
            111L,
            222L,
            "banner-generated.png",
            request,
            true
        )).thenReturn(addMediaModel);
        when(mediaService.addMedia("ADMIN", addMediaModel)).thenReturn(media);

        // when
        MediaModel actual = instance.addMedia(
            "ADMIN",
            111L,
            222L,
            request,
            true
        );

        // then
        ArgumentCaptor<Object> eventCaptor =
            ArgumentCaptor.forClass(Object.class);

        verify(mediaValidator).validate(request);
        verify(mediaService).generateMediaFileName(
            "https://cdn.example.com/banner.png",
            "image"
        );
        verify(mediaService).containsMedia((String) null);
        verify(requestToModelConverter).toModel(
            111L,
            222L,
            "banner-generated.png",
            request,
            true
        );
        verify(mediaService).addMedia("ADMIN", addMediaModel);
        verify(eventHandlerManager, times(2)).handleEvent(eventCaptor.capture());

        Asserts.assertEquals(actual, media);
        List<Object> events = eventCaptor.getAllValues();
        Asserts.assertEqualsType(events.get(0), MediaUploadEvent.class);
        MediaUploadEvent uploadEvent = (MediaUploadEvent) events.get(0);
        Asserts.assertEquals(uploadEvent.getByAdminId(), 111L);
        Asserts.assertEquals(uploadEvent.getByUserId(), 222L);
        Asserts.assertEquals(uploadEvent.getUploadFrom(), "ADMIN");
        Asserts.assertEquals(uploadEvent.getOwnerAdminId(), 111L);
        Asserts.assertEquals(uploadEvent.getOwnerUserId(), 222L);
        Asserts.assertEquals(
            uploadEvent.getMediaUrl(),
            "https://cdn.example.com/banner.png"
        );
        Asserts.assertEquals(
            uploadEvent.getFileMetadata().getMediaType(),
            MediaType.IMAGE
        );
        Asserts.assertEquals(
            uploadEvent.getFileMetadata().getExtension(),
            "png"
        );
        Asserts.assertEqualsType(events.get(1), MediaAddedEvent.class);
        MediaAddedEvent addedEvent = (MediaAddedEvent) events.get(1);
        Asserts.assertEquals(addedEvent.getMedia(), media);
        Asserts.assertEquals(addedEvent.getByAdminId(), 111L);
        Asserts.assertEquals(addedEvent.getByUserId(), 222L);
        Asserts.assertEquals(request.getOriginalName(), null);

        InOrder inOrder = inOrder(
            mediaValidator,
            mediaService,
            requestToModelConverter,
            eventHandlerManager
        );
        inOrder.verify(mediaValidator).validate(request);
        inOrder.verify(eventHandlerManager).handleEvent(
            isA(MediaUploadEvent.class)
        );
        inOrder.verify(mediaService).generateMediaFileName(
            "https://cdn.example.com/banner.png",
            "image"
        );
        inOrder.verify(mediaService).containsMedia((String) null);
        inOrder.verify(requestToModelConverter).toModel(
            111L,
            222L,
            "banner-generated.png",
            request,
            true
        );
        inOrder.verify(mediaService).addMedia("ADMIN", addMediaModel);
        inOrder.verify(eventHandlerManager).handleEvent(any(MediaAddedEvent.class));
    }

    @Test
    public void addMediaFromUrlRequestGeneratesNewOriginalNameWhenDuplicateTest() {
        // given: an original name that already belongs to another media
        AddMediaFromUrlRequest request = new AddMediaFromUrlRequest();
        request.setType(MediaType.IMAGE);
        request.setUrl("https://cdn.example.com/banner.png");
        request.setOriginalName("banner.png");
        AddMediaModel addMediaModel = AddMediaModel.builder()
            .ownerAdminId(111L)
            .ownerUserId(222L)
            .fileName("banner-generated.png")
            .build();
        MediaModel media = MediaModel.builder()
            .id(910L)
            .name("banner-generated.png")
            .build();
        when(mediaService.generateMediaFileName(
            "https://cdn.example.com/banner.png",
            "image"
        )).thenReturn("banner-generated.png");
        when(mediaService.containsMedia("banner.png")).thenReturn(true);
        when(requestToModelConverter.toModel(
            111L,
            222L,
            "banner-generated.png",
            request,
            true
        )).thenReturn(addMediaModel);
        when(mediaService.addMedia("ADMIN", addMediaModel)).thenReturn(media);

        // when: adding a media whose original name already exists
        MediaModel actual = instance.addMedia(
            "ADMIN",
            111L,
            222L,
            request,
            true
        );

        // then: the original name must be regenerated to a new unique one
        // instead of colliding with the existing media's name
        verify(mediaValidator).validate(request);
        verify(mediaService).generateMediaFileName(
            "https://cdn.example.com/banner.png",
            "image"
        );
        verify(mediaService).containsMedia("banner.png");
        verify(requestToModelConverter).toModel(
            111L,
            222L,
            "banner-generated.png",
            request,
            true
        );
        verify(mediaService).addMedia("ADMIN", addMediaModel);
        verify(eventHandlerManager).handleEvent(isA(MediaUploadEvent.class));
        verify(eventHandlerManager).handleEvent(isA(MediaAddedEvent.class));
        verify(mediaService)
            .saveMediaOriginalNameMetaIfNotExists(910L, "banner.png");

        Asserts.assertEquals(actual, media);
        String newOriginalName = request.getOriginalName();
        Asserts.assertTrue(!"banner.png".equals(newOriginalName));
        Asserts.assertTrue(newOriginalName.endsWith("-banner.png"));
        Asserts.assertTrue(
            newOriginalName.matches("\\d{17}Z-\\d+-banner\\.png")
        );
    }

    @Test
    public void generateNewMediaOriginalNameIfNeedKeepsNameWhenNotDuplicateTest() {
        // given: no other media is using this name
        when(mediaService.containsMedia("unique.png")).thenReturn(false);

        // when
        String actual = instance.generateNewMediaOriginalNameIfNeed("unique.png");

        // then: the original name is kept as is
        Asserts.assertEquals(actual, "unique.png");
        verify(mediaService).containsMedia("unique.png");
    }

    @Test
    public void generateNewMediaOriginalNameIfNeedGeneratesNewNameWhenDuplicateTest() {
        // given: another media is already using this name
        when(mediaService.containsMedia("duplicate.png")).thenReturn(true);

        // when
        String actual = instance
            .generateNewMediaOriginalNameIfNeed("duplicate.png");

        // then: a new unique name is generated, keeping the original name
        // as a suffix so it stays traceable
        Asserts.assertTrue(!"duplicate.png".equals(actual));
        Asserts.assertTrue(actual.endsWith("-duplicate.png"));
        Asserts.assertTrue(actual.matches("\\d{17}Z-\\d+-duplicate\\.png"));
        verify(mediaService).containsMedia("duplicate.png");
    }

    @Test
    public void generateNewMediaOriginalNameIfNeedGeneratesDifferentNamesOnEachDuplicateCallTest() {
        // given: two separate uploads with the same colliding name
        when(mediaService.containsMedia("collision.png")).thenReturn(true);

        // when
        String first = instance
            .generateNewMediaOriginalNameIfNeed("collision.png");
        String second = instance
            .generateNewMediaOriginalNameIfNeed("collision.png");

        // then: each generated name must be unique so concurrent uploads
        // never overwrite one another
        Asserts.assertTrue(!first.equals(second));
        verify(mediaService, times(2)).containsMedia("collision.png");
    }

    private static class CapturingServletOutputStream
        extends ServletOutputStream {

        private final ByteArrayOutputStream outputStream =
            new ByteArrayOutputStream();

        @Override
        public boolean isReady() {
            return true;
        }

        @Override
        public void setWriteListener(WriteListener writeListener) {
        }

        @Override
        public void write(int b) {
            outputStream.write(b);
        }

        public String asString() {
            return new String(
                outputStream.toByteArray(),
                StandardCharsets.UTF_8
            );
        }
    }

    @Test
    public void resolveMediaTypeShouldUseHighestPriorityCustomTypeTest() {
        // given
        FileMetadata fileMetadata = FileMetadata.builder()
            .mimeType("model/gltf-binary")
            .extension("glb")
            .mediaType(MediaType.FILE)
            .fileSize(100L)
            .build();
        MediaTypeResolver lowPriorityResolver = mock(MediaTypeResolver.class);
        when(lowPriorityResolver.getPriority()).thenReturn(1);
        when(lowPriorityResolver.resolveMediaType("ADMIN", fileMetadata))
            .thenReturn("EBOOK");
        MediaTypeResolver highPriorityResolver = mock(MediaTypeResolver.class);
        when(highPriorityResolver.getPriority()).thenReturn(5);
        when(highPriorityResolver.resolveMediaType("ADMIN", fileMetadata))
            .thenReturn("MODEL_3D");
        when(singletonFactory.getSingletonsOf(MediaTypeResolver.class))
            .thenReturn(Arrays.asList(lowPriorityResolver, highPriorityResolver));

        // when
        FileMetadata actual = instance.resolveMediaType(
            "ADMIN",
            fileMetadata,
            false
        );

        // then
        Asserts.assertEquals(actual.getMediaTypeText(), "MODEL_3D");
        Asserts.assertEquals(actual.getMediaFolder(), "model_3ds");
        Asserts.assertEquals(actual.getMediaType(), MediaType.FILE);
        Asserts.assertEquals(actual.getMimeType(), "model/gltf-binary");
        Asserts.assertEquals(actual.getExtension(), "glb");
        Asserts.assertEquals(actual.getFileSize(), 100L);
        Asserts.assertEquals(fileMetadata.getMediaTypeText(), "FILE");
        verify(lowPriorityResolver, never()).resolveMediaType(
            any(String.class),
            any(FileMetadata.class)
        );
        verify(singletonFactory).getSingletonsOf(MediaTypeResolver.class);
        verifyNoMoreInteractions(singletonFactory);
    }

    @Test
    public void resolveMediaTypeShouldSkipInvalidAndBuiltInTypesTest() {
        // given
        FileMetadata fileMetadata = FileMetadata.builder()
            .mimeType("application/epub+zip")
            .extension("epub")
            .mediaType(MediaType.DOCUMENT)
            .fileSize(100L)
            .build();
        MediaTypeResolver builtInResolver = mock(MediaTypeResolver.class);
        when(builtInResolver.getPriority()).thenReturn(10);
        when(builtInResolver.resolveMediaType("USER", fileMetadata))
            .thenReturn("IMAGE");
        MediaTypeResolver invalidResolver = mock(MediaTypeResolver.class);
        when(invalidResolver.getPriority()).thenReturn(9);
        when(invalidResolver.resolveMediaType("USER", fileMetadata))
            .thenReturn("../ebook");
        MediaTypeResolver blankResolver = mock(MediaTypeResolver.class);
        when(blankResolver.getPriority()).thenReturn(8);
        when(blankResolver.resolveMediaType("USER", fileMetadata))
            .thenReturn("");
        MediaTypeResolver validResolver = mock(MediaTypeResolver.class);
        when(validResolver.getPriority()).thenReturn(1);
        when(validResolver.resolveMediaType("USER", fileMetadata))
            .thenReturn("EBOOK");
        when(singletonFactory.getSingletonsOf(MediaTypeResolver.class))
            .thenReturn(
                Arrays.asList(
                    validResolver,
                    blankResolver,
                    invalidResolver,
                    builtInResolver
                )
            );

        // when
        FileMetadata actual = instance.resolveMediaType(
            "USER",
            fileMetadata,
            false
        );

        // then
        Asserts.assertEquals(actual.getMediaTypeText(), "EBOOK");
        Asserts.assertEquals(actual.getMediaFolder(), "ebooks");
        Asserts.assertEquals(actual.getMediaType(), MediaType.DOCUMENT);
        verify(singletonFactory).getSingletonsOf(MediaTypeResolver.class);
        verifyNoMoreInteractions(singletonFactory);
    }

    @Test
    public void resolveMediaTypeShouldKeepBuiltInTypeWhenNoResolverMatchesTest() {
        // given
        FileMetadata fileMetadata = FileMetadata.builder()
            .mimeType("video/mp4")
            .extension("mp4")
            .mediaType(MediaType.VIDEO)
            .fileSize(100L)
            .build();
        MediaTypeResolver resolver = mock(MediaTypeResolver.class);
        when(singletonFactory.getSingletonsOf(MediaTypeResolver.class))
            .thenReturn(Collections.singletonList(resolver));

        // when
        FileMetadata actual = instance.resolveMediaType(
            "USER",
            fileMetadata,
            false
        );

        // then
        Asserts.assertTrue(actual == fileMetadata);
        Asserts.assertEquals(actual.getMediaTypeText(), "VIDEO");
        Asserts.assertEquals(actual.getMediaFolder(), "videos");
        verify(resolver).resolveMediaType("USER", fileMetadata);
        verify(singletonFactory).getSingletonsOf(MediaTypeResolver.class);
        verifyNoMoreInteractions(singletonFactory);
    }

    @Test
    public void resolveMediaTypeShouldNotChangeAvatarTest() {
        // given
        FileMetadata fileMetadata = FileMetadata.builder()
            .mimeType("image/png")
            .extension("png")
            .mediaType(MediaType.AVATAR)
            .fileSize(100L)
            .build();

        // when
        FileMetadata actual = instance.resolveMediaType(
            "USER",
            fileMetadata,
            true
        );

        // then
        Asserts.assertTrue(actual == fileMetadata);
        Asserts.assertEquals(actual.getMediaTypeText(), "AVATAR");
        Asserts.assertEquals(actual.getMediaFolder(), "avatars");
        verifyNoMoreInteractions(singletonFactory);
    }

    @Test
    public void validateMaxDiskUsageWhenUnlimitedShouldNotReadDiskTest() {
        // given
        when(settingService.getMaxDiskUsagePercentage()).thenReturn(0);

        // when
        instance.validateMaxDiskUsage(Long.MAX_VALUE);

        // then
        verify(settingService).getMaxDiskUsagePercentage();
        verify(fileSystemManager, never()).getDiskUsedPercentage(anyLong());
    }

    @Test
    public void validateMaxDiskUsageWhenUnderLimitShouldPassTest() {
        // given
        when(settingService.getMaxDiskUsagePercentage()).thenReturn(95);
        when(fileSystemManager.getDiskUsedPercentage(1024L)).thenReturn(94.99D);

        // when
        instance.validateMaxDiskUsage(1024L);

        // then
        verify(settingService).getMaxDiskUsagePercentage();
        verify(fileSystemManager).getDiskUsedPercentage(1024L);
    }

    @Test
    public void validateMaxDiskUsageWhenReachLimitExactlyShouldPassTest() {
        // given
        when(settingService.getMaxDiskUsagePercentage()).thenReturn(95);
        when(fileSystemManager.getDiskUsedPercentage(1024L)).thenReturn(95D);

        // when
        instance.validateMaxDiskUsage(1024L);

        // then
        verify(settingService).getMaxDiskUsagePercentage();
        verify(fileSystemManager).getDiskUsedPercentage(1024L);
    }

    @Test
    public void validateMaxDiskUsageWhenExceedLimitShouldThrowDiskUsageExceededTest() {
        // given
        when(settingService.getMaxDiskUsagePercentage()).thenReturn(95);
        when(fileSystemManager.getDiskUsedPercentage(1024L)).thenReturn(95.01D);

        // when
        Throwable e = Asserts.assertThrows(() ->
            instance.validateMaxDiskUsage(1024L)
        );

        // then
        Asserts.assertEqualsType(e, HttpBadRequestException.class);
        Asserts.assertEquals(
            ((HttpBadRequestException) e).getData(),
            singletonMap("diskUsage", "exceeded")
        );
        verify(settingService).getMaxDiskUsagePercentage();
        verify(fileSystemManager).getDiskUsedPercentage(1024L);
    }

    @Test
    public void addMediaFromRequestWhenDiskUsageExceededShouldNotStoreFileTest()
        throws Exception {
        // given
        HttpServletRequest request = mock(HttpServletRequest.class);
        HttpServletResponse response = mock(HttpServletResponse.class);
        Part filePart = mock(Part.class);
        FileUploader fileUploader = mock(FileUploader.class);
        FileMetadata fileMetadata = FileMetadata.builder()
            .mimeType("image/png")
            .extension("png")
            .mediaType(MediaType.IMAGE)
            .fileSize(500L)
            .build();
        when(settingService.getMaxUploadFileSize()).thenReturn(2048L);
        when(settingService.getMediaUpDownloaderName()).thenReturn("local");
        when(mediaUpDownloaderManager.getMediaUpDownloaderByName("local"))
            .thenReturn(null);
        when(singletonFactory.getSingletonCast(FileUploader.class))
            .thenReturn(fileUploader);
        when(request.getPart("file")).thenReturn(filePart);
        when(mediaValidator.validateFilePart(filePart, false))
            .thenReturn(fileMetadata);
        when(filePart.getSize()).thenReturn(500L);
        when(settingService.getMaxDiskUsagePercentage()).thenReturn(90);
        when(fileSystemManager.getDiskUsedPercentage(500L)).thenReturn(90.5D);

        // when
        Throwable e = Asserts.assertThrows(() ->
            instance.addMedia(
                request,
                response,
                "local",
                101L,
                202L,
                false,
                false
            )
        );

        // then
        Asserts.assertEqualsType(e, HttpBadRequestException.class);
        Asserts.assertEquals(
            ((HttpBadRequestException) e).getData(),
            singletonMap("diskUsage", "exceeded")
        );
        verify(settingService).getMaxUploadFileSize();
        verify(settingService).getMediaUpDownloaderName();
        verify(mediaUpDownloaderManager).getMediaUpDownloaderByName("local");
        verify(singletonFactory).getSingletonCast(FileUploader.class);
        verify(singletonFactory).getSingletonsOf(MediaTypeResolver.class);
        verify(request).getPart("file");
        verify(mediaValidator).validateFilePart(filePart, false);
        verify(eventHandlerManager).handleEvent(isA(MediaUploadEvent.class));
        verify(filePart).getSize();
        verify(settingService).getMaxDiskUsagePercentage();
        verify(fileSystemManager).getDiskUsedPercentage(500L);
        verify(fileSystemManager, never()).getMediaFilePath(
            any(String.class),
            any(String.class)
        );
        verify(mediaService, never()).addMedia(
            any(String.class),
            any(AddMediaModel.class)
        );
        verifyNoMoreInteractions(
            request,
            response,
            filePart,
            fileUploader,
            singletonFactory
        );
    }

    @Test
    public void replaceMediaFromRequestWhenDiskUsageExceededShouldCountKeptOldFileTest()
        throws Exception {
        // given
        HttpServletRequest request = mock(HttpServletRequest.class);
        HttpServletResponse response = mock(HttpServletResponse.class);
        AsyncContext asyncContext = mock(AsyncContext.class);
        Part filePart = mock(Part.class);
        FileUploader fileUploader = mock(FileUploader.class);
        @SuppressWarnings("unchecked")
        Predicate<MediaModel> validMediaCondition = mock(Predicate.class);
        MediaModel media = MediaModel.builder()
            .id(654L)
            .name("cover.png")
            .uploadFrom("local")
            .type(MediaType.IMAGE)
            .ownerAdminId(111L)
            .build();
        FileMetadata fileMetadata = FileMetadata.builder()
            .mimeType("image/png")
            .extension("png")
            .mediaType(MediaType.IMAGE)
            .fileSize(100L)
            .build();
        File mediaFolder = Files.createTempDirectory("replace-media-disk-").toFile();
        mediaFolder.deleteOnExit();
        File mediaFilePath = new File(mediaFolder, "cover.png");
        mediaFilePath.deleteOnExit();
        byte[] oldContent = "old-content".getBytes(StandardCharsets.UTF_8);
        Files.write(mediaFilePath.toPath(), oldContent);
        long expectedAdditionalSize = 100L + oldContent.length;

        when(mediaService.getMediaById(654L)).thenReturn(media);
        when(validMediaCondition.test(media)).thenReturn(true);
        when(settingService.getMediaUpDownloaderName()).thenReturn("local");
        when(mediaUpDownloaderManager.getMediaUpDownloaderByName("local"))
            .thenReturn(null);
        when(singletonFactory.getSingletonCast(FileUploader.class))
            .thenReturn(fileUploader);
        when(request.getPart("file")).thenReturn(filePart);
        when(mediaValidator.validateFilePart(filePart, false))
            .thenReturn(fileMetadata);
        when(request.getAsyncContext()).thenReturn(asyncContext);
        when(
            fileSystemManager.getMediaFilePath(
                MediaType.IMAGE.getFolder(),
                "cover.png"
            )
        ).thenReturn(mediaFilePath);
        when(settingService.isAllowKeepingReplacedMedia()).thenReturn(true);
        when(filePart.getSize()).thenReturn(100L);
        when(settingService.getMaxDiskUsagePercentage()).thenReturn(80);
        when(fileSystemManager.getDiskUsedPercentage(expectedAdditionalSize))
            .thenReturn(85D);

        // when
        Throwable e = Asserts.assertThrows(() ->
            instance.replaceMedia(
                request,
                response,
                77L,
                88L,
                654L,
                validMediaCondition
            )
        );

        // then
        Asserts.assertEqualsType(e, HttpBadRequestException.class);
        Asserts.assertEquals(
            ((HttpBadRequestException) e).getData(),
            singletonMap("diskUsage", "exceeded")
        );
        Asserts.assertEquals(
            Arrays.asList(mediaFolder.list()),
            Collections.singletonList("cover.png")
        );
        Asserts.assertTrue(
            Arrays.equals(Files.readAllBytes(mediaFilePath.toPath()), oldContent)
        );
        verify(mediaService).getMediaById(654L);
        verify(validMediaCondition).test(media);
        verify(settingService).getMediaUpDownloaderName();
        verify(mediaUpDownloaderManager).getMediaUpDownloaderByName("local");
        verify(singletonFactory).getSingletonCast(FileUploader.class);
        verify(singletonFactory).getSingletonsOf(MediaTypeResolver.class);
        verify(request).getPart("file");
        verify(mediaValidator).validateFilePart(filePart, false);
        verify(eventHandlerManager).handleEvent(isA(MediaUploadEvent.class));
        verify(request).getAsyncContext();
        verify(fileSystemManager).getMediaFilePath(
            MediaType.IMAGE.getFolder(),
            "cover.png"
        );
        verify(settingService).isAllowKeepingReplacedMedia();
        verify(filePart).getSize();
        verify(settingService).getMaxDiskUsagePercentage();
        verify(fileSystemManager).getDiskUsedPercentage(expectedAdditionalSize);
        verify(mediaService, never()).saveMediaReplacedFileNameIfNotExists(
            anyLong(),
            any(String.class)
        );
        verifyNoMoreInteractions(
            request,
            response,
            asyncContext,
            filePart,
            fileUploader,
            validMediaCondition,
            singletonFactory
        );
    }

    @Test
    public void replaceMediaFromRequestWhenNotKeepingOldFileShouldCountOnlyNewFileTest()
        throws Exception {
        // given
        HttpServletRequest request = mock(HttpServletRequest.class);
        HttpServletResponse response = mock(HttpServletResponse.class);
        AsyncContext asyncContext = mock(AsyncContext.class);
        Part filePart = mock(Part.class);
        FileUploader fileUploader = mock(FileUploader.class);
        @SuppressWarnings("unchecked")
        Predicate<MediaModel> validMediaCondition = mock(Predicate.class);
        MediaModel media = MediaModel.builder()
            .id(654L)
            .name("cover.png")
            .uploadFrom("local")
            .type(MediaType.IMAGE)
            .ownerAdminId(111L)
            .build();
        FileMetadata fileMetadata = FileMetadata.builder()
            .mimeType("image/png")
            .extension("png")
            .mediaType(MediaType.IMAGE)
            .fileSize(100L)
            .build();
        File mediaFilePath = File.createTempFile("replace-media-disk-", ".png");
        mediaFilePath.deleteOnExit();
        Files.write(
            mediaFilePath.toPath(),
            "old-content".getBytes(StandardCharsets.UTF_8)
        );

        when(mediaService.getMediaById(654L)).thenReturn(media);
        when(validMediaCondition.test(media)).thenReturn(true);
        when(settingService.getMediaUpDownloaderName()).thenReturn("local");
        when(mediaUpDownloaderManager.getMediaUpDownloaderByName("local"))
            .thenReturn(null);
        when(singletonFactory.getSingletonCast(FileUploader.class))
            .thenReturn(fileUploader);
        when(request.getPart("file")).thenReturn(filePart);
        when(mediaValidator.validateFilePart(filePart, false))
            .thenReturn(fileMetadata);
        when(request.getAsyncContext()).thenReturn(asyncContext);
        when(
            fileSystemManager.getMediaFilePath(
                MediaType.IMAGE.getFolder(),
                "cover.png"
            )
        ).thenReturn(mediaFilePath);
        when(settingService.isAllowKeepingReplacedMedia()).thenReturn(false);
        when(filePart.getSize()).thenReturn(100L);
        when(settingService.getMaxDiskUsagePercentage()).thenReturn(80);
        when(fileSystemManager.getDiskUsedPercentage(100L)).thenReturn(81D);

        // when
        Throwable e = Asserts.assertThrows(() ->
            instance.replaceMedia(
                request,
                response,
                77L,
                88L,
                654L,
                validMediaCondition
            )
        );

        // then
        Asserts.assertEqualsType(e, HttpBadRequestException.class);
        verify(mediaService).getMediaById(654L);
        verify(validMediaCondition).test(media);
        verify(settingService).getMediaUpDownloaderName();
        verify(mediaUpDownloaderManager).getMediaUpDownloaderByName("local");
        verify(singletonFactory).getSingletonCast(FileUploader.class);
        verify(singletonFactory).getSingletonsOf(MediaTypeResolver.class);
        verify(request).getPart("file");
        verify(mediaValidator).validateFilePart(filePart, false);
        verify(eventHandlerManager).handleEvent(isA(MediaUploadEvent.class));
        verify(request).getAsyncContext();
        verify(fileSystemManager).getMediaFilePath(
            MediaType.IMAGE.getFolder(),
            "cover.png"
        );
        verify(settingService).isAllowKeepingReplacedMedia();
        verify(filePart).getSize();
        verify(settingService).getMaxDiskUsagePercentage();
        verify(fileSystemManager).getDiskUsedPercentage(100L);
        verifyNoMoreInteractions(
            request,
            response,
            asyncContext,
            filePart,
            fileUploader,
            validMediaCondition,
            singletonFactory
        );
    }

    @Test
    public void saveMediaFileFromUrlOrThrowWhenDiskUsageExceededShouldNotDownloadTest()
        throws Exception {
        // given
        String mediaUrl = "https://ezyplatform.com/images/logo.png";
        cachePublicAddressForHost("ezyplatform.com");
        File mediaFolder = Files.createTempDirectory(
            "save-media-from-url-disk-"
        ).toFile();
        mediaFolder.deleteOnExit();

        when(settingService.getMediaUpDownloaderName()).thenReturn("local");
        when(mediaUpDownloaderManager.getMediaUpDownloaderByName("local"))
            .thenReturn(null);
        when(fileSystemManager.getMediaFolderPath(MediaType.IMAGE.getFolder()))
            .thenReturn(mediaFolder);
        when(mediaService.generateMediaFileName(mediaUrl, "png"))
            .thenReturn("stored-logo.png");
        when(settingService.getMaxDiskUsagePercentage()).thenReturn(90);
        when(fileSystemManager.getDiskUsedPercentage(ZERO_LONG)).thenReturn(92D);

        // when
        Throwable e = Asserts.assertThrows(() ->
            instance.saveMediaFileFromUrlOrThrow(
                "ADMIN",
                101L,
                202L,
                SaveMediaFileFromUrlModel.builder()
                    .mediaType(MediaType.IMAGE.toString())
                    .mediaUrl(mediaUrl)
                    .build()
            )
        );

        // then
        Asserts.assertEqualsType(e, HttpBadRequestException.class);
        Asserts.assertEquals(
            ((HttpBadRequestException) e).getData(),
            singletonMap("diskUsage", "exceeded")
        );
        Asserts.assertEquals(mediaFolder.list().length, 0);
        verify(eventHandlerManager).handleEvent(isA(MediaUploadEvent.class));
        verify(settingService).getMediaUpDownloaderName();
        verify(mediaUpDownloaderManager).getMediaUpDownloaderByName("local");
        verify(fileSystemManager).getMediaFolderPath(MediaType.IMAGE.getFolder());
        verify(mediaService).generateMediaFileName(mediaUrl, "png");
        verify(settingService).getMaxDiskUsagePercentage();
        verify(fileSystemManager).getDiskUsedPercentage(ZERO_LONG);
        verify(httpClient, never()).download(
            any(String.class),
            any(File.class),
            any(String.class)
        );
        verify(mediaService, never()).addMedia(
            any(String.class),
            any(AddMediaModel.class)
        );
    }

    @Test
    public void saveMediaFileFromUrlOrThrowWhenDiskUsageExceededAfterDownloadShouldDeleteFileTest()
        throws Exception {
        // given
        String mediaUrl = "https://ezyplatform.com/images/logo.png";
        cachePublicAddressForHost("ezyplatform.com");
        File mediaFolder = Files.createTempDirectory(
            "save-media-from-url-disk-"
        ).toFile();
        mediaFolder.deleteOnExit();
        File mediaFile = new File(mediaFolder, "stored-logo.png");
        mediaFile.deleteOnExit();

        when(settingService.getMediaUpDownloaderName()).thenReturn("local");
        when(mediaUpDownloaderManager.getMediaUpDownloaderByName("local"))
            .thenReturn(null);
        when(fileSystemManager.getMediaFolderPath(MediaType.IMAGE.getFolder()))
            .thenReturn(mediaFolder);
        when(mediaService.generateMediaFileName(mediaUrl, "png"))
            .thenReturn("stored-logo.png");
        when(settingService.getMaxDiskUsagePercentage()).thenReturn(90);
        when(fileSystemManager.getDiskUsedPercentage(ZERO_LONG))
            .thenReturn(89D, 91D);
        when(
            httpClient.download(
                mediaUrl,
                mediaFolder,
                "stored-logo.png"
            )
        )
            .thenAnswer(answer -> {
                Files.write(mediaFile.toPath(), pngFileBytes());
                return new DownloadFileResult("logo.png", "stored-logo.png");
            });

        // when
        Throwable e = Asserts.assertThrows(() ->
            instance.saveMediaFileFromUrlOrThrow(
                "ADMIN",
                101L,
                202L,
                SaveMediaFileFromUrlModel.builder()
                    .mediaType(MediaType.IMAGE.toString())
                    .mediaUrl(mediaUrl)
                    .build()
            )
        );

        // then
        Asserts.assertEqualsType(e, HttpBadRequestException.class);
        Asserts.assertEquals(
            ((HttpBadRequestException) e).getData(),
            singletonMap("diskUsage", "exceeded")
        );
        Asserts.assertFalse(mediaFile.exists());
        verify(eventHandlerManager).handleEvent(isA(MediaUploadEvent.class));
        verify(settingService).getMediaUpDownloaderName();
        verify(mediaUpDownloaderManager).getMediaUpDownloaderByName("local");
        verify(fileSystemManager).getMediaFolderPath(MediaType.IMAGE.getFolder());
        verify(mediaService).generateMediaFileName(mediaUrl, "png");
        verify(settingService, times(2)).getMaxDiskUsagePercentage();
        verify(fileSystemManager, times(2)).getDiskUsedPercentage(ZERO_LONG);
        verify(httpClient).download(
            mediaUrl,
            mediaFolder,
            "stored-logo.png"
        );
        verify(mediaService, never()).addMedia(
            any(String.class),
            any(AddMediaModel.class)
        );
    }

    private static byte[] pngFileBytes() {
        return new byte[] {
            -119, 80, 78, 71, 13, 10, 26, 10, 0, 0, 0, 13, 73, 72, 68,
            82, 0, 0, 0, 1, 0, 0, 0, 1, 8, 2, 0, 0, 0, -112, 119, 83,
            -34, 0, 0, 0, 12, 73, 68, 65, 84, 8, -41, 99, -8, -49, -64,
            0, 0, 3, 1, 1, 0, -55, -2, -110, -17, 0, 0, 0, 0, 73, 69,
            78, 68, -82, 66, 96, -126
        };
    }

    private static void cachePublicAddressForHost(String host)
        throws Exception {
        Field addressCacheField = InetAddress.class.getDeclaredField(
            "addressCache"
        );
        addressCacheField.setAccessible(true);
        Object addressCache = addressCacheField.get(null);
        Method putMethod = addressCache.getClass().getDeclaredMethod(
            "put",
            String.class,
            InetAddress[].class
        );
        putMethod.setAccessible(true);
        putMethod.invoke(
            addressCache,
            host,
            new InetAddress[] {
                InetAddress.getByAddress(
                    host,
                    new byte[] {93, (byte) 184, (byte) 216, 34}
                )
            }
        );
    }
}
