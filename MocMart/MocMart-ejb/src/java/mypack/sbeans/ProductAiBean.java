package mypack.sbeans;

import jakarta.ejb.EJB;
import jakarta.ejb.Stateless;
import jakarta.json.JsonObject;
import jakarta.json.JsonValue;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import mypack.dto.ProductAiSuggestionDTO;
import mypack.ebeans.Brand;
import mypack.ebeans.Category;

@Stateless
public class ProductAiBean implements ProductAiBeanLocal {

    @EJB
    private ProductFacadeLocal productFacade;

    @EJB
    private CategoryFacadeLocal categoryFacade;

    @EJB
    private BrandFacadeLocal brandFacade;

    @EJB
    private LocalAiClientService localAiClient;

    @Override
    public ProductAiSuggestionDTO suggestProduct(String productName, String existingUnit,
                                                 String imageBase64, String imageMimeType) {
        ProductAiSuggestionDTO dto = new ProductAiSuggestionDTO();
        dto.setModelUsed(localAiClient.getModelName());

        boolean hasName = productName != null && !productName.isBlank();
        boolean hasImage = imageBase64 != null && !imageBase64.isBlank();

        if (!hasName && !hasImage) {
            dto.setSuccess(false);
            dto.setErrorMessage("Enter a product name or select a product image before using AI Auto-Fill.");
            return dto;
        }

        try {
            // Buoc 1: Lay du lieu that tu DB (Categories + khoang gia + Brands)
            List<Object[]> catContexts = productFacade.getCategoryPriceContext();
            List<Category> allCategories = categoryFacade.findAll();
            List<Brand> allBrands = brandFacade.findAll();

            Set<Integer> validCategoryIds = new HashSet<>();
            StringBuilder catBuilder = new StringBuilder();
            if (!catContexts.isEmpty()) {
                for (Object[] row : catContexts) {
                    int cid = ((Number) row[0]).intValue();
                    String cname = String.valueOf(row[1]);
                    long count = ((Number) row[2]).longValue();
                    long minP = ((Number) row[3]).longValue();
                    long maxP = ((Number) row[4]).longValue();
                    long avgP = ((Number) row[5]).longValue();
                    validCategoryIds.add(cid);
                    catBuilder.append(String.format("- category_id=%d | name=\"%s\" | so_sp=%d | khoang_gia=%d..%d VND (TB: %d VND)%n",
                            cid, cname, count, minP, maxP, avgP));
                }
            } else {
                for (Category c : allCategories) {
                    validCategoryIds.add(c.getCategoryId());
                    catBuilder.append(String.format("- category_id=%d | name=\"%s\"%n", c.getCategoryId(), c.getCategoryName()));
                }
            }

            Set<Integer> validBrandIds = new HashSet<>();
            StringBuilder brandBuilder = new StringBuilder();
            for (Brand b : allBrands) {
                validBrandIds.add(b.getBrandId());
                brandBuilder.append(String.format("- brand_id=%d | name=\"%s\"%n", b.getBrandId(), b.getBrandName()));
            }

            // Buoc 2: Ep AI chon trong danh sach that va tra ve JSON chuan hoa
            String systemInstruction = """
                    You are MộcMart's product catalog assistant.
                    Use only the supplied category and brand lists. Never invent IDs.
                    Match existing IDs when suitable. Otherwise return null IDs and concise English names in suggested_category_name and suggested_brand_name.
                    Read the product name and brand printed on the image carefully. Put the exact recognizable product name in suggested_product_name.
                    Infer unit and VND price from the product name, unit, image, and supplied category price ranges.
                    Description must contain exactly three lines:
                    Uses: ...
                    Usage: ...
                    Storage: ...
                    Return only this JSON object:
                    {"suggested_product_name":String|null,"category_id":Integer|null,"suggested_category_name":String|null,"brand_id":Integer|null,"suggested_brand_name":String|null,"unit":String,"suggested_price":Number,"description":String}
                    """;

            StringBuilder prompt = new StringBuilder();
            prompt.append("DANH SÁCH CATEGORY HIỆN CÓ TRONG DATABASE MỘCMART:\n").append(catBuilder).append("\n");
            prompt.append("DANH SÁCH BRAND HIỆN CÓ TRONG DATABASE MỘCMART:\n").append(brandBuilder).append("\n");
            prompt.append("THÔNG TIN SẢN PHẨM CẦN PHÂN TÍCH:\n");
            prompt.append("- Tên sản phẩm (Product Name): ").append(hasName ? productName.trim() : "(Chưa nhập tên, hãy nhận diện từ hình ảnh đính kèm)").append("\n");
            if (existingUnit != null && !existingUnit.isBlank()) {
                prompt.append("- Quy cách Admin đã nhập sẵn (Unit): ").append(existingUnit.trim())
                      .append(" (Hãy bám sát quy cách này để tính giá gợi ý chính xác nhất)\n");
            } else {
                prompt.append("- Quy cách (Unit): Chưa nhập (Hãy tự tách từ tên hoặc ảnh sản phẩm)\n");
            }

            JsonObject json = localAiClient.generateStructuredJson(systemInstruction, prompt.toString(), imageBase64, imageMimeType);

            // Buoc 3: Kiem tra chong ao giac ID truoc khi do ra form cho Admin duyet
            dto.setSuggestedProductName(extractNullableString(json, "suggested_product_name"));
            if (dto.getSuggestedProductName() == null && hasName) {
                dto.setSuggestedProductName(productName.trim());
            }

            Integer catId = extractNullableInt(json, "category_id");
            if (catId != null && validCategoryIds.contains(catId)) {
                dto.setCategoryId(catId);
            } else {
                dto.setCategoryId(null);
                dto.setSuggestedCategoryName(extractNullableString(json, "suggested_category_name"));
                if (dto.getSuggestedCategoryName() == null) {
                    dto.setSuggestedCategoryName(suggestCategoryName(productName, allCategories));
                }
            }

            Integer brId = extractNullableInt(json, "brand_id");
            if (brId != null && validBrandIds.contains(brId)) {
                dto.setBrandId(brId);
            } else {
                dto.setBrandId(null);
                dto.setSuggestedBrandName(extractNullableString(json, "suggested_brand_name"));
                if (dto.getSuggestedBrandName() == null) {
                    dto.setSuggestedBrandName(suggestBrandName(productName, allBrands));
                }
            }

            String unit = extractNullableString(json, "unit");
            if (existingUnit != null && !existingUnit.isBlank()) {
                dto.setUnit(existingUnit.trim());
            } else {
                dto.setUnit(unit != null && !unit.isBlank() ? unit : "1 sản phẩm");
            }

            BigDecimal rawPrice = extractNullableDecimal(json, "suggested_price");
            if (rawPrice != null && rawPrice.compareTo(BigDecimal.ZERO) > 0) {
                BigDecimal rounded = rawPrice.divide(BigDecimal.valueOf(1000), 0, RoundingMode.HALF_UP)
                        .multiply(BigDecimal.valueOf(1000));
                dto.setSuggestedPrice(rounded);
            } else {
                dto.setSuggestedPrice(BigDecimal.valueOf(100000));
            }

            String desc = extractNullableString(json, "description");
            dto.setDescription(desc != null ? desc : "Công dụng: Sản phẩm chất lượng cao tại MộcMart.\nCách dùng: Sử dụng trực tiếp theo hướng dẫn trên bao bì.\nBảo quản: Nơi khô ráo, thoáng mát, tránh ánh nắng trực tiếp.");
            dto.setSuccess(true);
            return dto;

        } catch (Exception ex) {
            dto.setSuccess(false);
            dto.setErrorMessage(ex.getMessage() != null ? ex.getMessage() : "Could not connect to the AI service. Enter the product details manually.");
            return dto;
        }
    }

    private String suggestCategoryName(String productName, List<Category> categories) {
        if (productName == null) return null;
        String normalized = productName.toLowerCase();
        for (Category category : categories) {
            String categoryName = category.getCategoryName();
            if (categoryName != null && normalized.contains(categoryName.toLowerCase())) {
                return null;
            }
        }
        String[] tokens = normalized.split("[\\s,\\-_/]+");
        if (containsAny(normalized, "da", "kem", "thuốc", "chăm sóc", "sức khỏe", "vitamin", "mỹ phẩm")) {
            return "Health & Beauty";
        }
        if (containsAny(normalized, "nước", "trà", "cà phê", "sữa", "juice", "drink")) {
            return "Beverages";
        }
        if (containsAny(normalized, "gạo", "mì", "bánh", "bột", "dầu ăn", "đường", "gia vị")) {
            return "Food & Groceries";
        }
        if (tokens.length > 0) {
            return "General " + capitalize(tokens[0]);
        }
        return null;
    }

    private String suggestBrandName(String productName, List<Brand> brands) {
        if (productName == null) return null;
        String normalized = productName.trim();
        for (Brand brand : brands) {
            String brandName = brand.getBrandName();
            if (brandName != null && normalized.toLowerCase().contains(brandName.toLowerCase())) {
                return null;
            }
        }
        String[] tokens = normalized.split("[\\s,\\-_/]+");
        if (tokens.length == 0) return null;
        String first = tokens[0].replaceAll("[^A-Za-zÀ-ỹ0-9]", "");
        if (first.length() < 2) return null;
        return capitalize(first);
    }

    private boolean containsAny(String value, String... terms) {
        for (String term : terms) {
            if (value.contains(term)) return true;
        }
        return false;
    }

    private String capitalize(String value) {
        if (value == null || value.isBlank()) return value;
        value = value.trim();
        return Character.toUpperCase(value.charAt(0)) + value.substring(1);
    }

    private Integer extractNullableInt(JsonObject obj, String key) {
        if (!obj.containsKey(key) || obj.isNull(key)) return null;
        JsonValue val = obj.get(key);
        if (val.getValueType() == JsonValue.ValueType.NUMBER) {
            return obj.getInt(key);
        }
        if (val.getValueType() == JsonValue.ValueType.STRING) {
            try {
                String s = obj.getString(key).trim();
                return s.isEmpty() || "null".equalsIgnoreCase(s) ? null : Integer.parseInt(s);
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }

    private String extractNullableString(JsonObject obj, String key) {
        if (!obj.containsKey(key) || obj.isNull(key)) return null;
        String s = obj.getString(key, "").trim();
        return (s.isEmpty() || "null".equalsIgnoreCase(s)) ? null : s;
    }

    private BigDecimal extractNullableDecimal(JsonObject obj, String key) {
        if (!obj.containsKey(key) || obj.isNull(key)) return null;
        JsonValue val = obj.get(key);
        if (val.getValueType() == JsonValue.ValueType.NUMBER) {
            return obj.getJsonNumber(key).bigDecimalValue();
        }
        if (val.getValueType() == JsonValue.ValueType.STRING) {
            try {
                String digits = obj.getString(key).replaceAll("[^0-9.]", "");
                return digits.isEmpty() ? null : new BigDecimal(digits);
            } catch (Exception ignored) {
                return null;
            }
        }
        return null;
    }
}
