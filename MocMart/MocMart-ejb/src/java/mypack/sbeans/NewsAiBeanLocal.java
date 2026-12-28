package mypack.sbeans;

import jakarta.ejb.Local;
import java.util.List;
import mypack.dto.NewsAiDraftDTO;

@Local
public interface NewsAiBeanLocal {
    /**
     * Writes a draft news article (title, summary, content) about the given products.
     * The result is only a draft: the admin edits it and publishes it.
     */
    NewsAiDraftDTO draftNews(List<Integer> productIds, String adminNote);
}
