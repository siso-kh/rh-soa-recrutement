<%@ page import="java.io.*,java.net.*,java.nio.charset.StandardCharsets" %><%
response.setCharacterEncoding("UTF-8");
response.setContentType("application/json; charset=UTF-8");
String service = request.getParameter("service");
String path = request.getParameter("path");
String base;
if ("candidature".equals(service)) base = System.getenv().getOrDefault("CANDIDATURE_SERVICE_URL", "http://localhost:8081");
else if ("entretien".equals(service)) base = System.getenv().getOrDefault("ENTRETIEN_SERVICE_URL", "http://localhost:8082");
else if ("onboarding".equals(service)) base = System.getenv().getOrDefault("ONBOARDING_SERVICE_URL", "http://localhost:8084");
else { response.setStatus(400); out.print("{\"error\":\"Unknown service\"}"); return; }
if (path == null || !path.startsWith("/") || path.contains("..") || path.contains("\\") || path.contains("\r") || path.contains("\n")) {
  response.setStatus(400); out.print("{\"error\":\"Invalid API path\"}"); return;
}
String method = request.getMethod();
if (!("GET".equals(method) || "POST".equals(method) || "PUT".equals(method) || "DELETE".equals(method))) {
  response.setStatus(405); out.print("{\"error\":\"Method not allowed\"}"); return;
}
HttpURLConnection conn = null;
try {
  conn = (HttpURLConnection) new URL(base + path).openConnection();
  conn.setRequestMethod(method);
  conn.setConnectTimeout(3000);
  conn.setReadTimeout(12000);
  conn.setRequestProperty("Accept", "application/json");
  if ("POST".equals(method) || "PUT".equals(method)) {
    conn.setDoOutput(true);
    conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
    try (InputStream input = request.getInputStream(); OutputStream output = conn.getOutputStream()) {
      input.transferTo(output);
    }
  }
  int status = conn.getResponseCode();
  response.setStatus(status);
  String contentType = conn.getContentType();
  if (contentType != null) response.setContentType(contentType);
  InputStream upstream = status >= 400 ? conn.getErrorStream() : conn.getInputStream();
  if (upstream != null) try (InputStream input = upstream; OutputStream output = response.getOutputStream()) { input.transferTo(output); }
} catch (Exception ex) {
  response.setStatus(502);
  out.print("{\"error\":\"Upstream service unavailable\",\"message\":\"" + ex.getClass().getSimpleName() + "\"}");
} finally { if (conn != null) conn.disconnect(); }
%>
