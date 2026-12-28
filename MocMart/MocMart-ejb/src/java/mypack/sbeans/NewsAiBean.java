package mypack.sbeans;

import jakarta.ejb.EJB;
import jakarta.ejb.Stateless;
import jakarta.json.JsonObject;
import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;
import mypack.dto.NewsAiDraftDTO;
import mypack.ebeans.Product;

@Stateless
public class NewsAiBean implements NewsAiBeanLocal {

    private static final int MAX_PRODUCTS = 5;

    @EJB
    private ProductFacadeLocal productFacade;

    @EJB
    private LocalAiClientService localAiClient;

    @Override
    public NewsAiDraftDTO draftNews(List<Integer> productIds, String adminNote) {
        NewsAiDraftDTO dto = new NewsAiDraftDTO();
        dto.setModelUsed(localAiClient.getModelName());

        if (productIds == null || productIds.isEmpty()) {
            dto.setErrorMessage("Select at least one product before using AI Draft.");
            return dto;
        }
        if (productIds.size() > MAX_PRODUCTS) {
            dto.setErrorMessage("Select at most " + MAX_PRODUCTS + " products so the draft stays focused.");
            return dto;
        }

        try {
            // Step 1: facts come from the database only.
            NumberFormat vnd = NumberFormat.getInstance(new Locale("vi", "VN"));
            StringBuilder facts = new StringBuilder();
            int n = 0;
            for (Integer pid : productIds) {
                Product p = productFacade.find(pid);
                if (p == null) continue;
                n++;
                facts.append(n).append(". ").append(p.getProductName())
                        .append(" | thương hiệu: ").append(p.getBrand().getBrandName())
                        .append(" | danh mục: ").append(p.getCategory().getCategoryName())
                        .append(" | quy cách: ").append(p.getUnit())
                        .append(" | giá: ").append(vnd.format(p.getUnitCost())).append(" VND");
                if (p.getDescription() != null && !p.getDescription().isBlank()) {
                    facts.append(" | mô tả: ").append(p.getDescription().replace('\n', ' ').trim());
                }
                facts.append('\n');
            }
            if (n == 0) {
                dto.setErrorMessage("The selected products no longer exist.");
                return dto;
            }

            // Step 2: ask the local model for a structured draft.
            String system = """
                    You are the content writer of MộcMart, an online supermarket in Can Tho, Vietnam.
                    Write a short news article in Vietnamese about the products supplied by the user.
                    Use only the supplied facts. Never invent discounts, awards, certificates, health claims, dates or numbers.
                    Tone: friendly, honest, not exaggerated.
                    Rules: "title" at most 120 characters. "summary" at most 250 characters, one or two sentences.
                    "content" has 3 to 4 short paragraphs separated by a blank line (use \\n\\n), mentions every product by name, and ends with a call to visit MộcMart.
                    Return only this JSON object: {"title":String,"summary":String,"content":String}
                    """;
            StringBuilder prompt = new StringBuilder();
            prompt.append("SẢN PHẨM CẦN VIẾT TIN (dữ liệu thật từ cơ sở dữ liệu MộcMart):\n").append(facts);
            if (adminNote != null && !adminNote.isBlank()) {
                prompt.append("\nGỢI Ý CHỦ ĐỀ CỦA ADMIN: ").append(adminNote.trim()).append('\n');
            }

            JsonObject json = localAiClient.generateStructuredJson(system, prompt.toString(), null, null, 900, 4096);

            String title = clean(json.getString("title", ""), 200);
            String summary = clean(json.getString("summary", ""), 300);
            String content = json.getString("content", "").trim();
            if (title.isEmpty() || content.isEmpty()) {
                dto.setErrorMessage("The AI returned an incomplete draft. Please try again.");
                return dto;
            }
            dto.setTitle(title);
            dto.setSummary(summary);
            dto.setContent(content);
            dto.setSuccess(true);
            return dto;
        } catch (Exception ex) {
            dto.setSuccess(false);
            dto.setErrorMessage(ex.getMessage() != null ? ex.getMessage()
                    : "Could not connect to the AI service. Write the article manually.");
            return dto;
        }
    }

    /** Trim and cut to the length of the database column. */
    private String clean(String s, int max) {
        String t = s == null ? "" : s.trim();
        return t.length() > max ? t.substring(0, max - 1).trim() + "…" : t;
    }
}
