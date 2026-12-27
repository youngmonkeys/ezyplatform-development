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

import com.tvd12.ezyfox.bean.annotation.EzyAutoBind;
import com.tvd12.ezyfox.util.EzyMapBuilder;
import com.tvd12.ezyhttp.core.constant.HttpMethod;
import com.tvd12.ezyhttp.core.constant.StatusCodes;
import com.tvd12.ezyhttp.core.response.ResponseEntity;
import com.tvd12.ezyhttp.server.core.handler.UnhandledErrorHandler;
import com.tvd12.ezyhttp.server.core.manager.RequestURIManager;
import lombok.Setter;
import org.youngmonkeys.ezyplatform.event.EventHandlerManager;
import org.youngmonkeys.ezyplatform.manager.EnvironmentManager;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import static com.tvd12.ezyfox.io.EzyStrings.exceptionToSimpleString;
import static com.tvd12.ezyhttp.server.core.constant.CoreConstants.ATTRIBUTE_MATCHED_URI;
import static java.util.Collections.singletonMap;
import static org.youngmonkeys.ezyplatform.constant.CommonConstants.EVENT_NAME_HANDLE_GLOBAL_REQUEST_ERROR;

/**
 * Handle all errors happen in when handle client's requests.
 * Because ezyplatform accepts only one <code>WebGlobalErrorHandler</code>,
 * so, you should not use it in a web-plugin, let's use it in a theme.
 * In a theme, you will need extend <code>WebGlobalErrorHandler</code> like this:
 * <pre>
 *     <code>@EzySingleton</code>
 *     public class MyWebGlobalErrorHandler extends WebGlobalErrorHandler {
 *         // do something
 *     }
 * </pre>
 */
@Setter
public class WebGlobalErrorHandler
    extends WebAbstractGlobalExceptionHandler
    implements UnhandledErrorHandler {

    @EzyAutoBind
    protected EnvironmentManager environmentManager;

    @EzyAutoBind
    protected EventHandlerManager eventHandlerManager;

    @EzyAutoBind
    protected RequestURIManager requestUriManager;

    @Override
    public Object processError(
        HttpMethod method,
        HttpServletRequest request,
        HttpServletResponse response,
        int errorStatusCode,
        Exception exception
    ) {
        String matchedUri = (String) request.getAttribute(ATTRIBUTE_MATCHED_URI);
        if (matchedUri == null) {
            matchedUri = request.getRequestURI();
        }
        boolean isApiUri = method != HttpMethod.GET
            || requestUriManager.isApiURI(method, matchedUri);
        Object result = eventHandlerManager.handleEvent(
            EVENT_NAME_HANDLE_GLOBAL_REQUEST_ERROR,
            EzyMapBuilder.mapBuilder()
                .put("method", method)
                .put("request", request)
                .put("response", response)
                .put("errorStatusCode", errorStatusCode)
                .put("exception", exception)
                .put("matchedUri", matchedUri)
                .put("isApiUri", isApiUri)
                .toMap()
        );
        if (result != null) {
            return result;
        }
        if (isApiUri) {
            return toResponseEntity(errorStatusCode, exception);
        }
        response.setStatus(errorStatusCode);
        return postProcessError(
            method,
            request,
            response,
            errorStatusCode,
            exception
        );
    }

    protected Object processError(
        HttpServletRequest request,
        int errorStatusCode,
        Exception exception
    ) {
        if (environmentManager.isDebugMode()) {
            return toResponseEntity(errorStatusCode, exception);
        }
        if (errorStatusCode == StatusCodes.NOT_ACCEPTABLE) {
            return ResponseEntity
                .status(StatusCodes.NOT_ACCEPTABLE)
                .build();
        } else if (errorStatusCode == StatusCodes.INTERNAL_SERVER_ERROR) {
            return newServerErrorViewBuilder()
                .addVariable(
                    "exceptionMessage",
                    exceptionToSimpleString(exception)
                )
                .build();
        } else if (errorStatusCode == StatusCodes.BAD_REQUEST) {
            return newBadRequestViewBuilder()
                .addVariable(
                    "errorData",
                    EzyMapBuilder.mapBuilder()
                        .put(
                            "exceptionMessage",
                            exceptionToSimpleString(exception)
                        )
                        .toMap()
                )
                .build();
        }
        return newNotFoundViewBuilder()
            .addVariable(
                "errorData",
                EzyMapBuilder.mapBuilder()
                    .put(
                        "exceptionMessage",
                        exceptionToSimpleString(exception)
                    )
                    .toMap()
            )
            .build();
    }

    protected Object postProcessError(
        HttpMethod method,
        HttpServletRequest request,
        HttpServletResponse response,
        int errorStatusCode,
        Exception exception
    ) {
        return processError(request, errorStatusCode, exception);
    }

    private ResponseEntity toResponseEntity(
        int errorStatusCode,
        Exception exception
    ) {
        return ResponseEntity.status(errorStatusCode)
            .body(
                singletonMap(
                    "error",
                    exception != null
                        ? exception.getClass().getName()
                        : String.valueOf(errorStatusCode)
                )
            )
            .build();
    }
}
