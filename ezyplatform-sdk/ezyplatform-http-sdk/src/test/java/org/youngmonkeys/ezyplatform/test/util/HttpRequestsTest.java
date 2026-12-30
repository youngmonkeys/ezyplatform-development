/*
 * Copyright 2024 youngmonkeys.org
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

package org.youngmonkeys.ezyplatform.test.util;

import com.tvd12.ezyhttp.server.core.request.RequestArguments;
import com.tvd12.test.assertion.Asserts;
import org.testng.annotations.Test;
import org.youngmonkeys.ezyplatform.exception.BadRequestException;

import javax.servlet.http.Cookie;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.Part;
import java.io.IOException;

import static java.util.Collections.singletonMap;
import static org.mockito.Mockito.*;
import static org.youngmonkeys.ezyplatform.util.HttpRequests.addLanguageToUri;
import static org.youngmonkeys.ezyplatform.util.HttpRequests.getAccessTokenFromHeaderOrCookie;
import static org.youngmonkeys.ezyplatform.util.HttpRequests.getPart;

public class HttpRequestsTest {

    @Test
    public void addLanguageToUriNormalCase() {
        // given
        String uri = "/hello";
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getParameter("lang")).thenReturn("vi");

        // when
        String actual = addLanguageToUri(
            request,
            uri
        );

        // then
        Asserts.assertEquals(actual, "/hello?lang=vi");
        verify(request, times(1)).getParameter("lang");
        verifyNoMoreInteractions(request);
    }

    @Test
    public void addLanguageToUriHasParamCase() {
        // given
        String uri = "/hello?value=world";
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getParameter("lang")).thenReturn("vi");

        // when
        String actual = addLanguageToUri(
            request,
            uri
        );

        // then
        Asserts.assertEquals(actual, "/hello?value=world&lang=vi");
        verify(request, times(1)).getParameter("lang");
        verifyNoMoreInteractions(request);
    }

    @Test
    public void addLanguageToUriNoLangCase() {
        // given
        String uri = "/hello?value=world";
        HttpServletRequest request = mock(HttpServletRequest.class);

        // when
        String actual = addLanguageToUri(
            request,
            uri
        );

        // then
        Asserts.assertEquals(actual, "/hello?value=world");
        verify(request, times(1)).getAttribute("lang");
        verify(request, times(1)).getHeader("lang");
        verify(request, times(1)).getParameter("lang");
        verify(request, times(1)).getCookies();
        verifyNoMoreInteractions(request);
    }

    @Test
    public void getAccessTokenFromNamedHeaderOrCookieFirstTest() {
        // given
        RequestArguments arguments = mock(RequestArguments.class);
        when(arguments.getHeaderOrCookieValue("a", "b")).thenReturn("token");
        when(arguments.getHeader("Authorization")).thenReturn("Bearer other");

        // when
        String actual = getAccessTokenFromHeaderOrCookie(arguments, "a", "b");

        // then
        Asserts.assertEquals(actual, "token");
    }

    @Test
    public void getAccessTokenFromBearerTest() {
        // given
        RequestArguments arguments = mock(RequestArguments.class);
        when(arguments.getHeader("Authorization")).thenReturn("Bearer token");

        // when
        String actual = getAccessTokenFromHeaderOrCookie(arguments, "a");

        // then
        Asserts.assertEquals(actual, "token");
    }

    @Test
    public void getAccessTokenIgnoresOtherSourcesTest() {
        for (String authorization : new String[] {null, "token", "Basic abc"}) {
            // given
            RequestArguments arguments = mock(RequestArguments.class);
            when(arguments.getHeader("Authorization"))
                .thenReturn(authorization);
            when(arguments.getParameter("a")).thenReturn("query-token");

            // when
            String actual = getAccessTokenFromHeaderOrCookie(arguments, "a");

            // then
            Asserts.assertNull(actual);
            verify(arguments, never()).getParameter("a");
        }
    }

    @Test
    public void getAccessTokenFromServletRequestHeaderFirstTest() {
        // given
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getHeader("a")).thenReturn("header-token");
        when(request.getHeader("Authorization")).thenReturn("Bearer other");
        when(request.getCookies()).thenReturn(
            new Cookie[] {new Cookie("a", "cookie-token")}
        );

        // when
        String actual = getAccessTokenFromHeaderOrCookie(request, "a");

        // then
        Asserts.assertEquals(actual, "header-token");
    }

    @Test
    public void getAccessTokenFromServletRequestCookieTest() {
        // given
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getParameter("b")).thenReturn("query-token");
        when(request.getHeader("Authorization")).thenReturn("Bearer other");
        when(request.getCookies()).thenReturn(
            new Cookie[] {
                new Cookie("c", "other"),
                new Cookie("b", ""),
                new Cookie("b", "cookie-token")
            }
        );

        // when
        String actual = getAccessTokenFromHeaderOrCookie(request, "a", "b");

        // then
        Asserts.assertEquals(actual, "cookie-token");
    }

    @Test
    public void getAccessTokenFromServletRequestBearerTest() {
        // given
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getHeader("Authorization")).thenReturn("Bearer token");

        // when
        String actual = getAccessTokenFromHeaderOrCookie(request, "a");

        // then
        Asserts.assertEquals(actual, "token");
    }

    @Test
    public void getAccessTokenFromServletRequestIgnoresOtherSourcesTest() {
        for (String authorization : new String[] {null, "token", "Basic abc"}) {
            // given
            HttpServletRequest request = mock(HttpServletRequest.class);
            when(request.getHeader("Authorization")).thenReturn(authorization);
            when(request.getParameter("a")).thenReturn("query-token");

            // when
            String actual = getAccessTokenFromHeaderOrCookie(request, "a");

            // then
            Asserts.assertNull(actual);
            verify(request, never()).getParameter("a");
        }
    }

    @Test
    public void getPartTest() throws Exception {
        // given
        HttpServletRequest request = mock(HttpServletRequest.class);
        Part part = mock(Part.class);
        when(request.getPart("file")).thenReturn(part);

        // when
        Part actual = getPart(request, "file");

        // then
        Asserts.assertEquals(actual, part);
    }

    @Test
    public void getPartOfMalformedMultipartTest() throws Exception {
        // given
        HttpServletRequest request = mock(HttpServletRequest.class);
        IOException error = new IOException("Incomplete parts");
        when(request.getPart("file")).thenThrow(error);

        // when
        Throwable e = Asserts.assertThrows(() ->
            getPart(request, "file")
        );

        // then
        Asserts.assertEqualsType(e, BadRequestException.class);
        Asserts.assertEquals(
            ((BadRequestException) e).getErrors(),
            singletonMap("multipart", "invalid")
        );
        Asserts.assertEquals(e.getCause(), error);
    }
}
