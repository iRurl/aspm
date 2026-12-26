package com.vuln.platform.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpInputMessage;
import org.springframework.http.MediaType;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;

public class Utf8Jackson2HttpMessageConverter extends MappingJackson2HttpMessageConverter {
   public Utf8Jackson2HttpMessageConverter(ObjectMapper objectMapper) {
      super(objectMapper);
      this.setDefaultCharset(StandardCharsets.UTF_8);
   }

   public Object read(Type type, Class<?> contextClass, HttpInputMessage inputMessage) throws IOException, HttpMessageNotReadableException {
      return super.read(type, contextClass, utf8Message(inputMessage));
   }

   protected Object readInternal(Class<?> clazz, HttpInputMessage inputMessage) throws IOException, HttpMessageNotReadableException {
      return super.readInternal(clazz, utf8Message(inputMessage));
   }

   private static HttpInputMessage utf8Message(HttpInputMessage inputMessage) {
      return new HttpInputMessage() {
         public InputStream getBody() throws IOException {
            return inputMessage.getBody();
         }

         public HttpHeaders getHeaders() {
            HttpHeaders headers = new HttpHeaders();
            headers.putAll(inputMessage.getHeaders());
            MediaType current = headers.getContentType();
            if (current != null && (MediaType.APPLICATION_JSON.includes(current) || current.getSubtype() != null && current.getSubtype().endsWith("+json"))) {
               headers.setContentType(new MediaType(current.getType(), current.getSubtype(), StandardCharsets.UTF_8));
            } else {
               headers.setContentType(new MediaType("application", "json", StandardCharsets.UTF_8));
            }

            return headers;
         }
      };
   }
}
