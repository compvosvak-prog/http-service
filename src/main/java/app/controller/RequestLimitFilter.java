package app.controller;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.InvalidMediaTypeException;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.json.JsonMapper;
import java.io.ByteArrayInputStream;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.List;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
public class RequestLimitFilter extends OncePerRequestFilter {
    private static final int MAX_BODY_BYTES = 64 * 1024;
    private final JsonMapper mapper;

    public RequestLimitFilter(JsonMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        if (request.getRequestURI().contains("//")) {
            error(response, 404, "not_found", "Такого адреса нет");
            return;
        }
        try {
            new QueryParams(request.getQueryString());
        } catch (ApiException e) {
            error(response, e.status(), e.code(), e.getMessage());
            return;
        }
        try {
            if (excludesJson(request)) {
                response.setStatus(HttpServletResponse.SC_NOT_ACCEPTABLE);
                return;
            }
        } catch (InvalidMediaTypeException e) {
            response.setStatus(HttpServletResponse.SC_NOT_ACCEPTABLE);
            return;
        }
        String method = request.getMethod();
        if (!method.equals("POST") && !method.equals("PUT")) {
            chain.doFilter(request, response);
            return;
        }
        if (request.getContentLengthLong() > MAX_BODY_BYTES) {
            error(response, 413, "payload_too_large", "Тело запроса больше 65536 байт");
            return;
        }
        byte[] body = request.getInputStream().readNBytes(MAX_BODY_BYTES + 1);
        if (body.length > MAX_BODY_BYTES) {
            error(response, 413, "payload_too_large", "Тело запроса больше 65536 байт");
            return;
        }
        chain.doFilter(new BufferedRequest(request, body), response);
    }

    // Явный запрет JSON важнее разрешения по маске */*.
    private boolean excludesJson(HttpServletRequest request) {
        var ranges = MediaType.parseMediaTypes(Collections.list(request.getHeaders("Accept")));
        MediaType best = null;
        for (MediaType range : ranges) {
            if (!range.includes(MediaType.APPLICATION_JSON)) {
                continue;
            }
            if (best == null || (best.isWildcardType() && !range.isWildcardType())
                    || (best.isWildcardSubtype() && !range.isWildcardSubtype())) {
                best = range;
            }
        }
        return best != null && best.getQualityValue() == 0;
    }

    private void error(HttpServletResponse response, int status, String code, String message) throws IOException {
        response.setStatus(status);
        response.setContentType("application/json");
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write(mapper.writeValueAsString(new GlobalExceptionHandler.ErrorBody(code, message)));
    }

    // Spring MVC читает тело повторно после проверки размера.
    private static class BufferedRequest extends HttpServletRequestWrapper {
        private final byte[] body;

        BufferedRequest(HttpServletRequest request, byte[] body) {
            super(request);
            this.body = body;
        }

        // Первый API принимал JSON даже без заголовка Content-Type.
        @Override
        public String getContentType() {
            String type = super.getContentType();
            return type == null ? "application/json" : type;
        }

        @Override
        public String getHeader(String name) {
            return name.equalsIgnoreCase("Content-Type") ? getContentType() : super.getHeader(name);
        }

        @Override
        public Enumeration<String> getHeaders(String name) {
            return name.equalsIgnoreCase("Content-Type")
                    ? Collections.enumeration(List.of(getContentType())) : super.getHeaders(name);
        }

        @Override
        public Enumeration<String> getHeaderNames() {
            var names = new ArrayList<>(Collections.list(super.getHeaderNames()));
            if (names.stream().noneMatch(n -> n.equalsIgnoreCase("Content-Type"))) {
                names.add("Content-Type");
            }
            return Collections.enumeration(names);
        }

        @Override
        public int getContentLength() { return body.length; }

        @Override
        public long getContentLengthLong() { return body.length; }

        @Override
        public BufferedReader getReader() {
            return new BufferedReader(new InputStreamReader(getInputStream(), StandardCharsets.UTF_8));
        }

        @Override
        public ServletInputStream getInputStream() {
            ByteArrayInputStream input = new ByteArrayInputStream(body);
            return new ServletInputStream() {
                @Override public int read() { return input.read(); }
                @Override public int read(byte[] b, int off, int len) { return input.read(b, off, len); }
                @Override public boolean isFinished() { return input.available() == 0; }
                @Override public boolean isReady() { return true; }
                @Override public void setReadListener(ReadListener listener) {
                    throw new UnsupportedOperationException("Используется синхронное чтение");
                }
            };
        }
    }
}
