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

package org.youngmonkeys.ezyplatform.web.controller;

import com.fasterxml.jackson.databind.JsonMappingException;
import com.fasterxml.jackson.databind.exc.InvalidFormatException;
import com.tvd12.ezyfox.bean.annotation.EzyAutoBind;
import com.tvd12.ezyfox.util.EzyMapBuilder;
import com.tvd12.ezyhttp.core.constant.HttpMethod;
import com.tvd12.ezyhttp.core.constant.StatusCodes;
import com.tvd12.ezyhttp.core.exception.DeserializeBodyException;
import com.tvd12.ezyhttp.core.exception.DeserializeValueException;
import com.tvd12.ezyhttp.core.exception.HttpForbiddenException;
import com.tvd12.ezyhttp.core.exception.HttpNotFoundException;
import com.tvd12.ezyhttp.core.exception.HttpUnauthorizedException;
import com.tvd12.ezyhttp.core.response.ResponseEntity;
import com.tvd12.ezyhttp.server.core.annotation.TryCatch;
import com.tvd12.ezyhttp.server.core.manager.RequestURIManager;
import com.tvd12.ezyhttp.server.core.request.RequestArguments;
import com.tvd12.ezyhttp.server.core.view.Redirect;
import lombok.Setter;
import org.eclipse.jetty.http.BadMessageException;
import org.eclipse.jetty.io.RuntimeIOException;
import org.eclipse.jetty.util.Utf8Appendable;
import org.youngmonkeys.ezyplatform.exception.AdminAccessTokenExpiredException;
import org.youngmonkeys.ezyplatform.exception.AdminInvalidAccessTokenException;
import org.youngmonkeys.ezyplatform.exception.BadRequestException;
import org.youngmonkeys.ezyplatform.exception.ForbiddenActionException;
import org.youngmonkeys.ezyplatform.exception.IncorrectPasswordException;
import org.youngmonkeys.ezyplatform.exception.JavascriptExecutionTimeoutException;
import org.youngmonkeys.ezyplatform.exception.PermissionDeniedException;
import org.youngmonkeys.ezyplatform.exception.ResourceNotFoundException;
import org.youngmonkeys.ezyplatform.exception.UserAccessTokenExpiredException;
import org.youngmonkeys.ezyplatform.exception.UserInvalidAccessTokenException;
import org.youngmonkeys.ezyplatform.exception.UserWaiting2FaAccessTokenException;
import org.youngmonkeys.ezyplatform.service.SettingService;
import org.youngmonkeys.ezyplatform.web.view.WebViews;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.nio.file.InvalidPathException;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import static com.tvd12.ezyfox.io.EzyStrings.exceptionToSimpleString;
import static com.tvd12.ezyfox.io.EzyStrings.isNotBlank;
import static java.util.Collections.singletonMap;
import static org.youngmonkeys.ezyplatform.util.HttpResponses.clearAdminAccessToken;
import static org.youngmonkeys.ezyplatform.util.HttpResponses.clearUserAccessToken;

@Setter
public class WebGlobalExceptionHandler
    extends WebAbstractGlobalExceptionHandler {

    @EzyAutoBind
    protected SettingService settingService;

    @EzyAutoBind
    protected RequestURIManager requestUriManager;

    @TryCatch(AdminInvalidAccessTokenException.class)
    public Object handle(
        RequestArguments arguments,
        AdminInvalidAccessTokenException e
    ) {
        logger.info("{}({})", e.getClass().getSimpleName(), e.getMessage());
        clearAdminAccessToken(arguments.getResponse());
        HttpMethod method = arguments.getMethod();
        String uriTemplate = arguments.getUriTemplate();
        if (requestUriManager.isApiURI(method, uriTemplate)) {
            return ResponseEntity.builder()
                .status(StatusCodes.UNAUTHORIZED)
                .body(Collections.singletonMap("token", "invalid"))
                .build();
        }
        return redirectToAdminLogin(arguments.getRequest());
    }

    @TryCatch(AdminAccessTokenExpiredException.class)
    public Object handle(
        RequestArguments arguments,
        AdminAccessTokenExpiredException e
    ) {
        logger.info("{}({})", e.getClass().getSimpleName(), e.getMessage());
        clearAdminAccessToken(arguments.getResponse());
        HttpMethod method = arguments.getMethod();
        String uriTemplate = arguments.getUriTemplate();
        if (requestUriManager.isApiURI(method, uriTemplate)) {
            return ResponseEntity.builder()
                .status(StatusCodes.UNAUTHORIZED)
                .body(Collections.singletonMap("adminToken", "expired"))
                .build();
        }
        return redirectToAdminLogin(arguments.getRequest());
    }

    @TryCatch(UserInvalidAccessTokenException.class)
    public Object handle(
        RequestArguments arguments,
        UserInvalidAccessTokenException e
    ) {
        logger.info("{}({})", e.getClass().getSimpleName(), e.getMessage());
        clearUserAccessToken(arguments.getResponse());
        HttpMethod method = arguments.getMethod();
        String uriTemplate = arguments.getUriTemplate();
        if (requestUriManager.isApiURI(method, uriTemplate)) {
            return ResponseEntity.builder()
                .status(StatusCodes.UNAUTHORIZED)
                .body(Collections.singletonMap("token", "invalid"))
                .build();
        }
        return WebViews.redirectToLogin(
            arguments.getRequest(),
            Boolean.TRUE
        );
    }

    @TryCatch(UserAccessTokenExpiredException.class)
    public Object handle(
        RequestArguments arguments,
        UserAccessTokenExpiredException e
    ) {
        logger.info("{}({})", e.getClass().getSimpleName(), e.getMessage());
        clearUserAccessToken(arguments.getResponse());
        HttpMethod method = arguments.getMethod();
        String uriTemplate = arguments.getUriTemplate();
        if (requestUriManager.isApiURI(method, uriTemplate)) {
            return ResponseEntity.builder()
                .status(StatusCodes.UNAUTHORIZED)
                .body(Collections.singletonMap("token", "expired"))
                .build();
        }
        return WebViews.redirectToLogin(
            arguments.getRequest(),
            Boolean.TRUE
        );
    }

    @TryCatch(UserWaiting2FaAccessTokenException.class)
    public Object handle(
        RequestArguments arguments,
        UserWaiting2FaAccessTokenException e
    ) {
        logger.info("{}({})", e.getClass().getSimpleName(), e.getMessage());
        HttpMethod method = arguments.getMethod();
        String uriTemplate = arguments.getUriTemplate();
        if (requestUriManager.isApiURI(method, uriTemplate)) {
            return ResponseEntity.builder()
                .status(StatusCodes.UNAUTHORIZED)
                .body(Collections.singletonMap("token", "waiting2fa"))
                .build();
        }
        return WebViews.redirectTo2Fa(arguments.getRequest());
    }

    @TryCatch(IncorrectPasswordException.class)
    public ResponseEntity handle(IncorrectPasswordException e) {
        logger.info("{}({})", e.getClass().getSimpleName(), e.getMessage());
        return ResponseEntity.badRequest(
            Collections.singletonMap("password", "incorrect")
        );
    }

    @TryCatch(BadRequestException.class)
    public Object handle(
        RequestArguments arguments,
        BadRequestException e
    ) {
        logger.info("{}({})", e.getClass().getSimpleName(), e.getMessage());
        HttpMethod method = arguments.getMethod();
        String uriTemplate = arguments.getUriTemplate();
        if (requestUriManager.isApiURI(method, uriTemplate)) {
            return ResponseEntity.badRequest(e.getErrors());
        }
        return newBadRequestViewBuilder()
            .addVariable("requestArguments", arguments)
            .addVariable("errorData", e.getErrors())
            .build();
    }

    @TryCatch(RuntimeIOException.class)
    public Object handle(
        RequestArguments arguments,
        RuntimeIOException e
    ) {
        logger.warn("read request content error", e);
        Map<String, String> errorData = singletonMap("multipart", "invalid");
        HttpMethod method = arguments.getMethod();
        String uriTemplate = arguments.getUriTemplate();
        if (requestUriManager.isApiURI(method, uriTemplate)) {
            return ResponseEntity.badRequest(errorData);
        }
        return newBadRequestViewBuilder()
            .addVariable("requestArguments", arguments)
            .addVariable("errorData", errorData)
            .build();
    }

    @TryCatch(BadMessageException.class)
    public Object handle(
        RequestArguments arguments,
        BadMessageException e
    ) {
        return handleCommonBadRequestException(arguments, e);
    }

    @TryCatch(InvalidPathException.class)
    public Object handle(
        RequestArguments arguments,
        InvalidPathException e
    ) {
        return handleCommonBadRequestException(arguments, e);
    }

    @TryCatch(Utf8Appendable.NotUtf8Exception.class)
    public Object handle(
        RequestArguments arguments,
        Utf8Appendable.NotUtf8Exception e
    ) {
        return handleCommonBadRequestException(arguments, e);
    }

    @TryCatch(IllegalArgumentException.class)
    public Object handle(
        RequestArguments arguments,
        IllegalArgumentException e
    ) {
        return handleCommonBadRequestException(arguments, e);
    }

    @TryCatch(ResourceNotFoundException.class)
    public Object handle(
        RequestArguments arguments,
        ResourceNotFoundException e
    ) {
        logger.info("{}({})", e.getClass().getSimpleName(), e.getMessage());
        HttpMethod method = arguments.getMethod();
        String uriTemplate = arguments.getUriTemplate();
        if (requestUriManager.isApiURI(method, uriTemplate)) {
            return ResponseEntity.notFound(
                e.getResponseData()
            );
        }
        return newNotFoundViewBuilder()
            .addVariable("resource", e.getResource())
            .addVariable("errorData", e.getResponseData())
            .build();
    }

    @TryCatch(HttpUnauthorizedException.class)
    public Object handle(
        RequestArguments arguments,
        HttpUnauthorizedException e
    ) {
        logger.info("{}({})", e.getClass().getSimpleName(), e.getMessage());
        HttpServletResponse response = arguments.getResponse();
        clearUserAccessToken(response);
        clearAdminAccessToken(response);
        HttpMethod method = arguments.getMethod();
        String uriTemplate = arguments.getUriTemplate();
        if (requestUriManager.isApiURI(method, uriTemplate)) {
            return ResponseEntity.builder()
                .status(StatusCodes.UNAUTHORIZED)
                .body(e.getData())
                .build();
        }
        return WebViews.redirectToLogin(
            arguments.getRequest(),
            Boolean.TRUE
        );
    }

    @TryCatch(HttpNotFoundException.class)
    public Object handle(
        RequestArguments arguments,
        HttpNotFoundException e
    ) {
        logger.info("{}({})", e.getClass().getSimpleName(), e.getMessage());
        HttpMethod method = arguments.getMethod();
        String uriTemplate = arguments.getUriTemplate();
        if (requestUriManager.isApiURI(method, uriTemplate)) {
            return ResponseEntity.notFound(e.getData());
        }
        return newNotFoundViewBuilder()
            .addVariable("errorData", e.getData())
            .build();
    }

    @TryCatch(ForbiddenActionException.class)
    public Object handle(
        RequestArguments arguments,
        ForbiddenActionException e
    ) {
        logger.info("{}({})", e.getClass().getSimpleName(), e.getMessage());
        HttpMethod method = arguments.getMethod();
        String uriTemplate = arguments.getUriTemplate();
        if (requestUriManager.isApiURI(method, uriTemplate)) {
            return ResponseEntity.status(
                    StatusCodes.FORBIDDEN
                )
                .body(e.getResponseData())
                .build();
        }
        return newPermissionDeniedViewBuilder()
            .addVariable("action", e.getAction())
            .addVariable("errorData", e.getResponseData())
            .build();
    }

    @TryCatch(PermissionDeniedException.class)
    public Object handle(
        RequestArguments arguments,
        PermissionDeniedException e
    ) {
        logger.info("{}({})", e.getClass().getSimpleName(), e.getMessage());
        HttpMethod method = arguments.getMethod();
        String uriTemplate = arguments.getUriTemplate();
        if (requestUriManager.isApiURI(method, uriTemplate)) {
            return ResponseEntity.status(
                    StatusCodes.FORBIDDEN
                )
                .body(singletonMap("permission", "denied"))
                .build();
        }
        return newPermissionDeniedViewBuilder()
            .addVariable(
                "errorData",
                EzyMapBuilder.mapBuilder()
                    .put("exceptionClass", e.getClass().getName())
                    .put("message", e.getMessage())
                    .toMap()
            )
            .build();
    }

    @TryCatch(HttpForbiddenException.class)
    public Object handle(
        RequestArguments arguments,
        HttpForbiddenException e
    ) {
        logger.info("{}({})", e.getClass().getSimpleName(), e.getMessage());
        HttpMethod method = arguments.getMethod();
        String uriTemplate = arguments.getUriTemplate();
        if (requestUriManager.isApiURI(method, uriTemplate)) {
            return ResponseEntity.status(
                    StatusCodes.FORBIDDEN
                )
                .body(e.getData())
                .build();
        }
        return newPermissionDeniedViewBuilder()
            .addVariable("errorData", e.getData())
            .build();
    }

    @TryCatch(JavascriptExecutionTimeoutException.class)
    public Object handle(
        RequestArguments arguments,
        JavascriptExecutionTimeoutException e
    ) {
        logger.warn(
            "{}({}), requestUri: {}",
            e.getClass().getSimpleName(),
            e.getMessage(),
            arguments.getRequest().getRequestURI(),
            e
        );
        HttpMethod method = arguments.getMethod();
        String uriTemplate = arguments.getUriTemplate();
        if (requestUriManager.isApiURI(method, uriTemplate)) {
            return ResponseEntity
                .status(StatusCodes.INTERNAL_SERVER_ERROR)
                .body(singletonMap("javascriptExecution", "timeout"))
                .build();
        }
        arguments.getResponse().setStatus(
            StatusCodes.INTERNAL_SERVER_ERROR
        );
        return newServerErrorViewBuilder()
            .addVariable(
                "exceptionMessage",
                exceptionToSimpleString(e)
            )
            .build();
    }

    @TryCatch(DeserializeBodyException.class)
    public Object handle(
        RequestArguments arguments,
        DeserializeBodyException e
    ) {
        logger.info("{}({})", e.getClass().getSimpleName(), e.getMessage(), e);
        HttpMethod method = arguments.getMethod();
        String uriTemplate = arguments.getUriTemplate();
        Map<String, String> errors = new HashMap<>();
        Throwable cause = e.getCause();
        if (cause instanceof InvalidFormatException) {
            InvalidFormatException ex = (InvalidFormatException) cause;
            for (JsonMappingException.Reference ref : ex.getPath()) {
                errors.put(ref.getFieldName(), "invalid");
            }
        } else {
            errors.put("fields", "invalid");
        }
        if (requestUriManager.isApiURI(method, uriTemplate)) {
            return ResponseEntity.badRequest(errors);
        }
        return newBadRequestViewBuilder()
            .addVariable("errorData", errors)
            .build();
    }

    @TryCatch(DeserializeValueException.class)
    public Object handle(
        RequestArguments arguments,
        DeserializeValueException e
    ) {
        logger.info("{}({})", e.getClass().getSimpleName(), e.getMessage(), e);
        HttpMethod method = arguments.getMethod();
        String uriTemplate = arguments.getUriTemplate();
        if (requestUriManager.isApiURI(method, uriTemplate)) {
            return ResponseEntity.badRequest(
                singletonMap(
                    e.getValueName(),
                    "invalid"
                )
            );
        }
        return newBadRequestViewBuilder()
            .addVariable(
                "errorData",
                EzyMapBuilder.mapBuilder()
                    .put("valueName", e.getValueName())
                    .put("value", e.getValue())
                    .put("outType", e.getOutType())
                    .toMap()
            )
            .build();
    }

    protected Object handleCommonBadRequestException(
        RequestArguments arguments,
        Exception e
    ) {
        logger.info("{}({})", e.getClass().getSimpleName(), e.getMessage(), e);
        HttpMethod method = arguments.getMethod();
        String uriTemplate = arguments.getUriTemplate();
        if (requestUriManager.isApiURI(method, uriTemplate)) {
            return ResponseEntity.badRequest(
                Collections.singletonMap("request", "invalid")
            );
        }
        return newBadRequestViewBuilder()
            .addVariable(
                "errorData",
                EzyMapBuilder.mapBuilder()
                    .put("exceptionMessage", exceptionToSimpleString(e))
                    .toMap()
            )
            .build();
    }

    protected Redirect redirectToAdminLogin(
        HttpServletRequest request
    ) {
        String adminLoginUri = settingService.getAdminUrl() +
            "/sso-web" +
            "?callbackUrl=" + request.getRequestURI();
        String queryString = request.getQueryString();
        if (isNotBlank(queryString)) {
            adminLoginUri += "?" + queryString;
        }
        return Redirect.builder()
            .uri(adminLoginUri)
            .build();
    }
}
