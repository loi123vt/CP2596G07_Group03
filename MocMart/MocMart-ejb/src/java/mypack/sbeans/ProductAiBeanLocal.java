package mypack.sbeans;

import jakarta.ejb.Local;
import mypack.dto.ProductAiSuggestionDTO;

@Local
public interface ProductAiBeanLocal {
    ProductAiSuggestionDTO suggestProduct(String productName, String existingUnit,
                                          String imageBase64, String imageMimeType);
}
