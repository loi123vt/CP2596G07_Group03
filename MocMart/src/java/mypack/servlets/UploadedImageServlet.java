package mypack.servlets;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;

@WebServlet("/product-images/*")
public class UploadedImageServlet extends HttpServlet {
    private static final Set<String> ALLOWED_FOLDERS = Set.of("products", "banners", "news");

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        String pathInfo = request.getPathInfo();
        if (pathInfo == null || !pathInfo.matches("/[a-z]+/[a-fA-F0-9-]+\\.(jpg|jpeg|png|webp|gif)")) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }

        String[] parts = pathInfo.substring(1).split("/", 2);
        if (parts.length != 2 || !ALLOWED_FOLDERS.contains(parts[0])) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }

        Path root = Path.of(System.getProperty("user.home"), "MocMartUploads", parts[0]).toAbsolutePath().normalize();
        Path file = root.resolve(parts[1]).normalize();
        if (!file.startsWith(root) || !Files.isRegularFile(file)) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }

        String contentType = getServletContext().getMimeType(file.getFileName().toString());
        response.setContentType(contentType != null ? contentType : "application/octet-stream");
        response.setHeader("X-Content-Type-Options", "nosniff");
        response.setHeader("Cache-Control", "public, max-age=31536000, immutable");
        response.setContentLengthLong(Files.size(file));
        Files.copy(file, response.getOutputStream());
    }
}
