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

package org.youngmonkeys.ezyplatform.web.test.controller;

import com.tvd12.ezyhttp.core.constant.HttpMethod;
import com.tvd12.ezyhttp.core.constant.StatusCodes;
import com.tvd12.ezyhttp.core.response.ResponseEntity;
import com.tvd12.ezyhttp.server.core.annotation.TryCatch;
import com.tvd12.ezyhttp.server.core.manager.RequestURIManager;
import com.tvd12.ezyhttp.server.core.request.RequestArguments;
import com.tvd12.ezyhttp.server.core.view.View;
import com.tvd12.test.assertion.Asserts;
import org.eclipse.jetty.io.RuntimeIOException;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;
import org.youngmonkeys.ezyplatform.exception.JavascriptExecutionTimeoutException;
import org.youngmonkeys.ezyplatform.web.controller.WebGlobalExceptionHandler;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.lang.reflect.Method;
import java.util.Map;

import static java.util.Collections.singletonMap;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;
import static org.youngmonkeys.ezyplatform.constant.CommonConstants.VIEW_VARIABLE_PAGE_TITLE;

public class WebGlobalExceptionHandlerTest {

    private RequestURIManager requestUriManager;
    private RequestArguments arguments;
    private HttpServletResponse response;
    private WebGlobalExceptionHandler instance;
    private static final String URI_TEMPLATE = "/scripts/{id}";
    private static final String REQUEST_URI = "/scripts/1";

    @BeforeMethod
    public void setUp() {
        requestUriManager = mock(RequestURIManager.class);
        arguments = mock(RequestArguments.class);
        response = mock(HttpServletResponse.class);
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getRequestURI()).thenReturn(REQUEST_URI);
        when(arguments.getRequest()).thenReturn(request);
        when(arguments.getResponse()).thenReturn(response);
        when(arguments.getUriTemplate()).thenReturn(URI_TEMPLATE);
        instance = new WebGlobalExceptionHandler();
        instance.setRequestUriManager(requestUriManager);
    }

    @AfterMethod
    public void verifyAll() {
        verifyNoMoreInteractions(requestUriManager, response);
    }

    @Test
    public void handleMalformedMultipartOfApiTest() {
        // given
        when(arguments.getMethod()).thenReturn(HttpMethod.POST);
        when(
            requestUriManager.isApiURI(HttpMethod.POST, URI_TEMPLATE)
        ).thenReturn(true);

        // when
        ResponseEntity actual = (ResponseEntity) instance.handle(
            arguments,
            new RuntimeIOException("Incomplete parts")
        );

        // then
        Map<String, String> body = actual.getBody();
        Asserts.assertEquals(actual.getStatus(), StatusCodes.BAD_REQUEST);
        Asserts.assertEquals(body, singletonMap("multipart", "invalid"));
        verify(requestUriManager).isApiURI(HttpMethod.POST, URI_TEMPLATE);
    }

    @Test
    public void handleMalformedMultipartOfViewTest() {
        // given
        when(arguments.getMethod()).thenReturn(HttpMethod.POST);
        when(
            requestUriManager.isApiURI(HttpMethod.POST, URI_TEMPLATE)
        ).thenReturn(false);

        // when
        View actual = (View) instance.handle(
            arguments,
            new RuntimeIOException("Incomplete parts")
        );

        // then
        Map<String, String> errorData = actual.getVariable("errorData");
        Asserts.assertEquals(actual.getTemplate(), "ezycommon/errors/400");
        Asserts.assertEquals(errorData, singletonMap("multipart", "invalid"));
        verify(requestUriManager).isApiURI(HttpMethod.POST, URI_TEMPLATE);
    }

    @Test
    public void handleJavascriptExecutionTimeoutOfApiTest() {
        // given
        when(arguments.getMethod()).thenReturn(HttpMethod.POST);
        when(
            requestUriManager.isApiURI(HttpMethod.POST, URI_TEMPLATE)
        ).thenReturn(true);

        // when
        ResponseEntity actual = (ResponseEntity) instance.handle(
            arguments,
            new JavascriptExecutionTimeoutException(10000)
        );

        // then
        Map<String, String> body = actual.getBody();
        Asserts.assertEquals(
            actual.getStatus(),
            StatusCodes.INTERNAL_SERVER_ERROR
        );
        Asserts.assertEquals(
            body,
            singletonMap("javascriptExecution", "timeout")
        );
        verify(requestUriManager).isApiURI(HttpMethod.POST, URI_TEMPLATE);
        verify(response, never()).setStatus(
            StatusCodes.INTERNAL_SERVER_ERROR
        );
    }

    @Test
    public void handleJavascriptExecutionTimeoutOfViewTest() {
        // given
        when(arguments.getMethod()).thenReturn(HttpMethod.GET);
        when(
            requestUriManager.isApiURI(HttpMethod.GET, URI_TEMPLATE)
        ).thenReturn(false);

        // when
        View actual = (View) instance.handle(
            arguments,
            new JavascriptExecutionTimeoutException(10000)
        );

        // then
        String pageTitle = actual.getVariable(VIEW_VARIABLE_PAGE_TITLE);
        String exceptionMessage = actual.getVariable("exceptionMessage");
        Asserts.assertEquals(actual.getTemplate(), "ezycommon/errors/500");
        Asserts.assertEquals(pageTitle, "server_error");
        Asserts.assertEquals(
            exceptionMessage,
            JavascriptExecutionTimeoutException.class.getName() +
                ": javascript execution exceeded 10000 ms"
        );
        verify(requestUriManager).isApiURI(HttpMethod.GET, URI_TEMPLATE);
        verify(response).setStatus(StatusCodes.INTERNAL_SERVER_ERROR);
    }

    @Test
    public void javascriptExecutionTimeoutHandlerIsRegisteredTest() throws Exception {
        // given
        Method method = WebGlobalExceptionHandler.class.getMethod(
            "handle",
            RequestArguments.class,
            JavascriptExecutionTimeoutException.class
        );

        // when
        Class<?>[] actual = method.getAnnotation(TryCatch.class).value();

        // then
        Asserts.assertEquals(actual.length, 1);
        Asserts.assertEquals(
            actual[0],
            JavascriptExecutionTimeoutException.class
        );
    }
}
