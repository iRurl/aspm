package com.vuln.platform.discovery;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpRequest;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.client.ClientHttpRequestExecution;
import org.springframework.http.client.ClientHttpRequestInterceptor;
import org.springframework.http.client.ClientHttpResponse;
import org.springframework.stereotype.Component;

@Component
public class ToolHttpLogInterceptor implements ClientHttpRequestInterceptor {
   private final ToolExchangeLogger logger;

   public ToolHttpLogInterceptor(ToolExchangeLogger logger) {
      this.logger = logger;
   }

   public ClientHttpResponse intercept(HttpRequest request, byte[] body, ClientHttpRequestExecution execution) throws IOException {
      long start = System.nanoTime();
      URI uri = request.getURI();
      String method = request.getMethod() == null ? "" : request.getMethod().name();
      HttpHeaders requestHeaders = request.getHeaders();

      try {
         ClientHttpResponse response = execution.execute(request, body);
         InputStream raw = response.getBody();
         byte[] responseBody = raw == null ? new byte[0] : raw.readAllBytes();
         long elapsed = (System.nanoTime() - start) / 1000000L;
         this.logger.http(method, uri, requestHeaders, body, response.getStatusCode().value(), response.getHeaders(), responseBody, elapsed, null);
         return new ToolHttpLogInterceptor.ReplayResponse(response, responseBody);
      } catch (Exception var14) {
         long elapsedx = (System.nanoTime() - start) / 1000000L;
         this.logger
            .http(
               method,
               uri,
               requestHeaders,
               body,
               null,
               null,
               null,
               elapsedx,
               var14.getClass().getSimpleName() + ": " + (var14.getMessage() == null ? "" : var14.getMessage())
            );
         if (var14 instanceof IOException io) {
            throw io;
         } else if (var14 instanceof RuntimeException runtime) {
            throw runtime;
         } else {
            throw new IOException(var14);
         }
      }
   }

   private static final class ReplayResponse implements ClientHttpResponse {
      private final ClientHttpResponse delegate;
      private final byte[] body;

      private ReplayResponse(ClientHttpResponse delegate, byte[] body) {
         this.delegate = delegate;
         this.body = body;
      }

      public HttpStatusCode getStatusCode() throws IOException {
         return this.delegate.getStatusCode();
      }

      public String getStatusText() throws IOException {
         return this.delegate.getStatusText();
      }

      public void close() {
         this.delegate.close();
      }

      public InputStream getBody() {
         return new ByteArrayInputStream(this.body);
      }

      public HttpHeaders getHeaders() {
         return this.delegate.getHeaders();
      }
   }
}
