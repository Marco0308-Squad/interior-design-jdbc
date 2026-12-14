package com.interior.web;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.interior.dao.ClientDao;
import com.interior.dao.MaterialDao;
import com.interior.dao.ProjectDao;
import com.interior.model.Client;
import com.interior.model.Material;
import com.interior.model.Project;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.Executors;

/**
 * Tiny REST API + static file server (no Spring, just JDK HttpServer).
 *
 * Endpoints:
 *   GET    /api/stats
 *   GET    /api/clients
 *   POST   /api/clients
 *   DELETE /api/clients/{id}
 *
 *   GET    /api/projects?status=PLANNED
 *   GET    /api/projects/{id}
 *   POST   /api/projects
 *   PUT    /api/projects/{id}
 *   PATCH  /api/projects/{id}/status
 *   DELETE /api/projects/{id}
 *
 *   GET    /api/projects/{id}/materials
 *   POST   /api/projects/{id}/materials
 *   DELETE /api/materials/{id}
 */
public class ApiServer {
    private final int port;
    private final Gson gson = new GsonBuilder().serializeNulls().create();
    private final ClientDao clientDao = new ClientDao();
    private final ProjectDao projectDao = new ProjectDao();
    private final MaterialDao materialDao = new MaterialDao();

    public ApiServer(int port) {
        this.port = port;
    }

    public void start() throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", port), 0);

        server.createContext("/api/stats", this::handleStats);
        server.createContext("/api/clients", this::handleClients);
        server.createContext("/api/projects", this::handleProjects);
        server.createContext("/api/materials", this::handleMaterials);
        server.createContext("/", this::handleStatic);

        server.setExecutor(Executors.newFixedThreadPool(8));
        server.start();
        System.out.println("[WEB] Interior Design dashboard running at http://127.0.0.1:" + port);
    }

    /* --------------------------------------------------------------- stats */

    private void handleStats(HttpExchange ex) throws IOException {
        try {
            if (!"GET".equals(ex.getRequestMethod())) { send(ex, 405, error("Method not allowed")); return; }
            Map<String, Object> stats = new LinkedHashMap<>(projectDao.stats());
            stats.put("clients", clientDao.findAll().size());
            sendJson(ex, 200, stats);
        } catch (Exception e) {
            sendError(ex, e);
        }
    }

    /* ------------------------------------------------------------- clients */

    private void handleClients(HttpExchange ex) throws IOException {
        try {
            String method = ex.getRequestMethod();
            String[] parts = pathParts(ex);

            if (parts.length == 3 && "GET".equals(method)) {
                sendJson(ex, 200, clientDao.findAll());
                return;
            }
            if (parts.length == 3 && "POST".equals(method)) {
                Client c = gson.fromJson(body(ex), Client.class);
                if (c.name == null || c.name.isBlank()) { send(ex, 400, error("name is required")); return; }
                sendJson(ex, 201, clientDao.insert(c));
                return;
            }
            if (parts.length == 4 && "DELETE".equals(method)) {
                int id = parseInt(parts[3]);
                boolean ok = clientDao.delete(id);
                sendJson(ex, ok ? 200 : 404, Map.of("ok", ok));
                return;
            }
            send(ex, 404, error("Not found"));
        } catch (Exception e) {
            sendError(ex, e);
        }
    }

    /* ------------------------------------------------------------ projects */

    private void handleProjects(HttpExchange ex) throws IOException {
        try {
            String method = ex.getRequestMethod();
            String[] parts = pathParts(ex); // /api/projects[/id[/materials|/status]]
            Map<String, String> q = query(ex.getRequestURI());

            // GET /api/projects?status=
            if (parts.length == 3 && "GET".equals(method)) {
                sendJson(ex, 200, projectDao.findAll(q.get("status")));
                return;
            }
            // POST /api/projects
            if (parts.length == 3 && "POST".equals(method)) {
                Project p = gson.fromJson(body(ex), Project.class);
                String err = validateProject(p);
                if (err != null) { send(ex, 400, error(err)); return; }
                sendJson(ex, 201, projectDao.insert(p));
                return;
            }
            // GET /api/projects/{id}
            if (parts.length == 4 && "GET".equals(method)) {
                Project p = projectDao.findById(parseInt(parts[3]));
                if (p == null) { send(ex, 404, error("Project not found")); return; }
                Map<String, Object> out = new LinkedHashMap<>();
                out.put("project", p);
                out.put("materials", materialDao.findByProject(p.id));
                out.put("materialTotal", materialDao.totalForProject(p.id));
                sendJson(ex, 200, out);
                return;
            }
            // PUT /api/projects/{id}
            if (parts.length == 4 && "PUT".equals(method)) {
                int id = parseInt(parts[3]);
                Project p = gson.fromJson(body(ex), Project.class);
                String err = validateProject(p);
                if (err != null) { send(ex, 400, error(err)); return; }
                Project updated = projectDao.update(id, p);
                if (updated == null) { send(ex, 404, error("Project not found")); return; }
                sendJson(ex, 200, updated);
                return;
            }
            // DELETE /api/projects/{id}
            if (parts.length == 4 && "DELETE".equals(method)) {
                boolean ok = projectDao.delete(parseInt(parts[3]));
                sendJson(ex, ok ? 200 : 404, Map.of("ok", ok));
                return;
            }
            // PATCH /api/projects/{id}/status
            if (parts.length == 5 && "status".equals(parts[4]) && "PATCH".equals(method)) {
                int id = parseInt(parts[3]);
                JsonObject body = gson.fromJson(body(ex), JsonObject.class);
                String status = body != null && body.get("status") != null ? body.get("status").getAsString() : null;
                if (!isValidStatus(status)) { send(ex, 400, error("status must be PLANNED, IN_PROGRESS or COMPLETED")); return; }
                boolean ok = projectDao.updateStatus(id, status);
                sendJson(ex, ok ? 200 : 404, Map.of("ok", ok, "status", status));
                return;
            }
            // GET/POST /api/projects/{id}/materials
            if (parts.length == 5 && "materials".equals(parts[4])) {
                int projectId = parseInt(parts[3]);
                if ("GET".equals(method)) {
                    Map<String, Object> out = new LinkedHashMap<>();
                    out.put("items", materialDao.findByProject(projectId));
                    out.put("total", materialDao.totalForProject(projectId));
                    sendJson(ex, 200, out);
                    return;
                }
                if ("POST".equals(method)) {
                    Material m = gson.fromJson(body(ex), Material.class);
                    if (m.name == null || m.name.isBlank()) { send(ex, 400, error("material name is required")); return; }
                    m.projectId = projectId;
                    if (m.quantity == null) m.quantity = BigDecimal.ONE;
                    if (m.unitCost == null) m.unitCost = BigDecimal.ZERO;
                    sendJson(ex, 201, materialDao.insert(m));
                    return;
                }
            }

            send(ex, 404, error("Not found"));
        } catch (Exception e) {
            sendError(ex, e);
        }
    }

    /* ----------------------------------------------------------- materials */

    private void handleMaterials(HttpExchange ex) throws IOException {
        try {
            String[] parts = pathParts(ex); // /api/materials/{id}
            if (parts.length == 4 && "DELETE".equals(ex.getRequestMethod())) {
                boolean ok = materialDao.delete(parseInt(parts[3]));
                sendJson(ex, ok ? 200 : 404, Map.of("ok", ok));
                return;
            }
            send(ex, 404, error("Not found"));
        } catch (Exception e) {
            sendError(ex, e);
        }
    }

    /* -------------------------------------------------------------- static */

    private void handleStatic(HttpExchange ex) throws IOException {
        try {
            if (!"GET".equals(ex.getRequestMethod())) { send(ex, 405, error("Method not allowed")); return; }
            String path = ex.getRequestURI().getPath();
            if (path == null || path.equals("/")) path = "/index.html";

            // prevent path traversal
            if (path.contains("..")) { send(ex, 400, error("Bad path")); return; }

            String resource = "static" + path;
            try (InputStream in = ApiServer.class.getClassLoader().getResourceAsStream(resource)) {
                if (in == null) {
                    // SPA-style fallback for non-file routes
                    try (InputStream idx = ApiServer.class.getClassLoader().getResourceAsStream("static/index.html")) {
                        if (idx == null) { send(ex, 404, error("Not found")); return; }
                        byte[] bytes = idx.readAllBytes();
                        sendBytes(ex, 200, "text/html; charset=utf-8", bytes);
                    }
                    return;
                }
                byte[] bytes = in.readAllBytes();
                sendBytes(ex, 200, contentType(path), bytes);
            }
        } catch (Exception e) {
            sendError(ex, e);
        }
    }

    /* ------------------------------------------------------------- helpers */

    private String validateProject(Project p) {
        if (p == null) return "Invalid JSON body";
        if (p.clientId <= 0) return "clientId is required";
        if (p.title == null || p.title.isBlank()) return "title is required";
        if (p.roomType == null || p.roomType.isBlank()) return "roomType is required";
        if (p.style == null || p.style.isBlank()) return "style is required";
        if (p.budget == null || p.budget.compareTo(BigDecimal.ZERO) < 0) return "budget must be >= 0";
        if (p.status != null && !p.status.isBlank() && !isValidStatus(p.status)) return "status must be PLANNED, IN_PROGRESS or COMPLETED";
        return null;
    }

    private boolean isValidStatus(String s) {
        return "PLANNED".equals(s) || "IN_PROGRESS".equals(s) || "COMPLETED".equals(s);
    }

    private String[] pathParts(HttpExchange ex) {
        String p = ex.getRequestURI().getPath();
        if (p.endsWith("/")) p = p.substring(0, p.length() - 1);
        return p.split("/");
    }

    private Map<String, String> query(URI uri) {
        Map<String, String> map = new HashMap<>();
        String q = uri.getRawQuery();
        if (q == null || q.isBlank()) return map;
        for (String pair : q.split("&")) {
            int i = pair.indexOf('=');
            String k = i >= 0 ? decode(pair.substring(0, i)) : decode(pair);
            String v = i >= 0 ? decode(pair.substring(i + 1)) : "";
            map.put(k, v);
        }
        return map;
    }

    private String decode(String s) {
        return URLDecoder.decode(s, StandardCharsets.UTF_8);
    }

    private int parseInt(String s) {
        return Integer.parseInt(s);
    }

    private String body(HttpExchange ex) throws IOException {
        try (InputStream in = ex.getRequestBody()) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private void sendJson(HttpExchange ex, int status, Object payload) throws IOException {
        byte[] bytes = gson.toJson(payload).getBytes(StandardCharsets.UTF_8);
        sendBytes(ex, status, "application/json; charset=utf-8", bytes);
    }

    private void send(HttpExchange ex, int status, String json) throws IOException {
        sendBytes(ex, status, "application/json; charset=utf-8", json.getBytes(StandardCharsets.UTF_8));
    }

    private void sendBytes(HttpExchange ex, int status, String contentType, byte[] bytes) throws IOException {
        ex.getResponseHeaders().set("Content-Type", contentType);
        ex.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
        ex.getResponseHeaders().set("Access-Control-Allow-Methods", "GET,POST,PUT,PATCH,DELETE,OPTIONS");
        ex.getResponseHeaders().set("Access-Control-Allow-Headers", "Content-Type");
        if ("OPTIONS".equals(ex.getRequestMethod())) {
            ex.sendResponseHeaders(204, -1);
            ex.close();
            return;
        }
        ex.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(bytes);
        }
    }

    private void sendError(HttpExchange ex, Exception e) throws IOException {
        e.printStackTrace();
        String msg = e.getMessage() == null ? "Internal error" : e.getMessage();
        int status = (e instanceof NumberFormatException) ? 400 : 500;
        try {
            send(ex, status, error(msg));
        } catch (IOException ignored) {
            // response may already be committed
        }
    }

    private String error(String message) {
        return gson.toJson(Map.of("ok", false, "error", message));
    }

    private String contentType(String path) {
        if (path.endsWith(".html")) return "text/html; charset=utf-8";
        if (path.endsWith(".css")) return "text/css; charset=utf-8";
        if (path.endsWith(".js")) return "application/javascript; charset=utf-8";
        if (path.endsWith(".svg")) return "image/svg+xml";
        if (path.endsWith(".png")) return "image/png";
        if (path.endsWith(".json")) return "application/json; charset=utf-8";
        return "application/octet-stream";
    }
}
