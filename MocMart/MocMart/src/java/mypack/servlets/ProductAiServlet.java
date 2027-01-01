package mypack.servlets;

import jakarta.ejb.EJB;
import jakarta.json.Json;
import jakarta.json.JsonObject;
import jakarta.json.JsonObjectBuilder;
import jakarta.json.JsonReader;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import mypack.dto.ProductAiSuggestionDTO;
import mypack.ebeans.User;
import mypack.sbeans.ProductAiBeanLocal;

@WebServlet(name = "ProductAiServlet", urlPatterns = {"/admin/api/product-ai-autofill"})
public class ProductAiServlet extends HttpServlet {

    @EJB
    private ProductAiBeanLocal productAiBean;

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        req.setCharacterEncoding(StandardCharsets.UTF_8.name());
        resp.setCharacterEncoding(StandardCharsets.UTF_8.name());
        resp.setContentType("application/json; charset=UTF-8");

        HttpSession session = req.getSession(false);
        User user = (session != null) ? (User) session.getAttribute("loggedUser") : null;
        if (user == null || !"Admin".equals(user.getRole())) {
            resp.setStatus(HttpServletResponse.SC_FORBIDDEN);
            try (PrintWriter out = resp.getWriter()) {
                out.write("{\"success\":false,\"errorMessage\":\"Only admins can use product AI Auto-Fill.\"}");
            }
            return;
        }

        String productName = null;
        String unit = null;
        String imageBase64 = null;
        String imageMimeType = null;

        try (JsonReader reader = Json.createReader(req.getReader())) {
            JsonObject body = reader.readObject();
            productName = body.getString("productName", null);
            unit = body.getString("unit", null);
            imageBase64 = body.getString("imageBase64", null);
            imageMimeType = body.getString("imageMimeType", null);
        } catch (Exception e) {
            resp.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            try (PrintWriter out = resp.getWriter()) {
                out.write("{\"success\":false,\"errorMessage\":\"The submitted data is invalid.\"}");
            }
            return;
        }

        ProductAiSuggestionDTO dto = productAiBean.suggestProduct(productName, unit, imageBase64, imageMimeType);

        JsonObjectBuilder jb = Json.createObjectBuilder()
                .add("success", dto.isSuccess())
                .add("modelUsed", dto.getModelUsed() != null ? dto.getModelUsed() : "gemma3:4b")
                .add("source", dto.getSource() != null ? dto.getSource() : "");

        if (!dto.isSuccess()) {
            jb.add("errorMessage", dto.getErrorMessage() != null ? dto.getErrorMessage() : "Could not generate product suggestions.");
        } else {
            if (dto.getWarningMessage() != null) jb.add("warningMessage", dto.getWarningMessage());
            else jb.addNull("warningMessage");
            jb.add("suggestedProductName",
                    dto.getSuggestedProductName() != null ? dto.getSuggestedProductName() : "");

            if (dto.getCategoryId() != null) jb.add("categoryId", dto.getCategoryId());
            else jb.addNull("categoryId");

            if (dto.getSuggestedCategoryName() != null) jb.add("suggestedCategoryName", dto.getSuggestedCategoryName());
            else jb.addNull("suggestedCategoryName");

            if (dto.getBrandId() != null) jb.add("brandId", dto.getBrandId());
            else jb.addNull("brandId");

            if (dto.getSuggestedBrandName() != null) jb.add("suggestedBrandName", dto.getSuggestedBrandName());
            else jb.addNull("suggestedBrandName");

            jb.add("unit", dto.getUnit() != null ? dto.getUnit() : "");
            jb.add("suggestedPrice", dto.getSuggestedPrice() != null ? dto.getSuggestedPrice().longValue() : 0L);
            jb.add("description", dto.getDescription() != null ? dto.getDescription() : "");
        }

        try (PrintWriter out = resp.getWriter()) {
            out.write(jb.build().toString());
        }
    }
}
