package mypack.dto;

import java.io.Serializable;
import java.math.BigDecimal;

public class ProductAiSuggestionDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    private boolean success;
    private String errorMessage;
    private String warningMessage;
    private Integer categoryId;
    private String suggestedCategoryName;
    private Integer brandId;
    private String suggestedBrandName;
    private String suggestedProductName;
    private String unit;
    private BigDecimal suggestedPrice;
    private String description;
    private String modelUsed;
    private String source;

    public boolean isSuccess() { return success; }
    public void setSuccess(boolean success) { this.success = success; }
    public String getErrorMessage() { return errorMessage; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }
    public String getWarningMessage() { return warningMessage; }
    public void setWarningMessage(String warningMessage) { this.warningMessage = warningMessage; }
    public Integer getCategoryId() { return categoryId; }
    public void setCategoryId(Integer categoryId) { this.categoryId = categoryId; }
    public String getSuggestedCategoryName() { return suggestedCategoryName; }
    public void setSuggestedCategoryName(String suggestedCategoryName) { this.suggestedCategoryName = suggestedCategoryName; }
    public Integer getBrandId() { return brandId; }
    public void setBrandId(Integer brandId) { this.brandId = brandId; }
    public String getSuggestedBrandName() { return suggestedBrandName; }
    public void setSuggestedBrandName(String suggestedBrandName) { this.suggestedBrandName = suggestedBrandName; }
    public String getSuggestedProductName() { return suggestedProductName; }
    public void setSuggestedProductName(String suggestedProductName) { this.suggestedProductName = suggestedProductName; }
    public String getUnit() { return unit; }
    public void setUnit(String unit) { this.unit = unit; }
    public BigDecimal getSuggestedPrice() { return suggestedPrice; }
    public void setSuggestedPrice(BigDecimal suggestedPrice) { this.suggestedPrice = suggestedPrice; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getModelUsed() { return modelUsed; }
    public void setModelUsed(String modelUsed) { this.modelUsed = modelUsed; }
    public String getSource() { return source; }
    public void setSource(String source) { this.source = source; }
}
