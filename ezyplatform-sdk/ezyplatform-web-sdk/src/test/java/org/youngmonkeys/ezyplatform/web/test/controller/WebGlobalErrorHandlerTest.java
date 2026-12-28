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
import com.tvd12.ezyhttp.core.response.ResponseEntity;
import com.tvd12.ezyhttp.server.core.manager.RequestURIManager;
import com.tvd12.test.assertion.Asserts;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;
import org.youngmonkeys.ezyplatform.event.EventHandlerManager;
import org.youngmonkeys.ezyplatform.manager.EnvironmentManager;
import org.youngmonkeys.ezyplatform.web.controller.WebGlobalErrorHandler;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import static org.mockito.Matchers.any;
import static org.mockito.Matchers.anyInt;
import static org.mockito.Matchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

public class WebGlobalErrorHandlerTest {

    private EventHandlerManager eventHandlerManager;
    private RequestURIManager requestUriManager;
    private HttpServletRequest request;
    private HttpServletResponse response;
    private WebGlobalErrorHandler instance;

    private static final String URI = "/page";
    private static final Object ERROR_PAGE = new Object();

    @BeforeMethod
    public void setup() {
        eventHandlerManager = mock(EventHandlerManager.class);
        requestUriManager = new RequestURIManager();
        request = mock(HttpServletRequest.class);
        when(request.getRequestURI()).thenReturn(URI);
        response = mock(HttpServletResponse.class);
        instance = new WebGlobalErrorHandler() {
            @Override
            protected Object postProcessError(
                HttpMethod method,
                HttpServletRequest request,
                HttpServletResponse response,
                int errorStatusCode,
                Exception exception
            ) {
                return ERROR_PAGE;
            }
        };
        instance.setEnvironmentManager(mock(EnvironmentManager.class));
        instance.setEventHandlerManager(eventHandlerManager);
        instance.setRequestUriManager(requestUriManager);
    }

    @DataProvider
    public Object[][] statuses() {
        return new Object[][] {{400}, {404}, {500}};
    }

    @Test(dataProvider = "statuses")
    public void errorPageKeepsStatusTest(int status) {
        Object actual = processError(status);

        Asserts.assertTrue(actual == ERROR_PAGE);
        verify(response, times(1)).setStatus(status);
    }

    @Test
    public void apiErrorIsReturnedAsResponseEntityTest() {
        requestUriManager.addApiURI(HttpMethod.GET, URI);

        ResponseEntity actual = (ResponseEntity) processError(404);

        Asserts.assertEquals(actual.getStatus(), 404);
        verify(response, never()).setStatus(anyInt());
    }

    @Test
    public void eventHandlerResultIsKeptTest() {
        Object result = new Object();
        when(eventHandlerManager.handleEvent(anyString(), any()))
            .thenReturn(result);

        Object actual = processError(404);

        Asserts.assertTrue(actual == result);
        verify(response, never()).setStatus(anyInt());
    }

    private Object processError(int status) {
        return instance.processError(
            HttpMethod.GET,
            request,
            response,
            status,
            new Exception("test")
        );
    }
}
