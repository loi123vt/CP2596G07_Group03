/* Adds the three supplied campaign images as banners and published news.
   Safe to run more than once: image URLs are the stable identifiers. */
SET QUOTED_IDENTIFIER ON;
USE MocMartDB;
GO

IF NOT EXISTS (SELECT 1 FROM News WHERE ThumbnailURL = '/resources/images/campaigns/clean-food.png')
BEGIN
    INSERT INTO News (CreatedBy, Title, Summary, Content, ThumbnailURL, Status, ViewCount, CreatedAt, PublishedAt)
    VALUES (1,
        N'Clean Food, Naturally Delicious',
        N'Discover carefully selected, naturally flavorful staples for convenient family meals.',
        N'MocMart brings together carefully selected favorites for your everyday kitchen, from cold-pressed olive oil and wildflower honey to ST25 rice, roasted cashews, and oat granola.' + CHAR(10) + CHAR(10) +
        N'Visit each product page for details, pack sizes, and usage tips to help you choose what works for your family.',
        '/resources/images/campaigns/clean-food.png', 'PUBLISHED', 0, SYSDATETIME(), SYSDATETIME());
END;

IF NOT EXISTS (SELECT 1 FROM News WHERE ThumbnailURL = '/resources/images/campaigns/vietnamese-kitchen.png')
BEGIN
    INSERT INTO News (CreatedBy, Title, Summary, Content, ThumbnailURL, Status, ViewCount, CreatedAt, PublishedAt)
    VALUES (1,
        N'Wholesome Ingredients for the Vietnamese Kitchen',
        N'Bring familiar ingredients together for a more versatile kitchen and flavorful family meals.',
        N'From olive oil, honey, and sea salt to ST25 rice, fermented soy sauce, and cashews, these pantry staples can support a variety of home-cooked meals.' + CHAR(10) + CHAR(10) +
        N'Explore our glass food-storage set to keep ingredients organized between meals.',
        '/resources/images/campaigns/vietnamese-kitchen.png', 'PUBLISHED', 0, SYSDATETIME(), SYSDATETIME());
END;

IF NOT EXISTS (SELECT 1 FROM News WHERE ThumbnailURL = '/resources/images/campaigns/farm-fresh.png')
BEGIN
    INSERT INTO News (CreatedBy, Title, Summary, Content, ThumbnailURL, Status, ViewCount, CreatedAt, PublishedAt)
    VALUES (1,
        N'Fresh Choices from the Farm, Every Day',
        N'Start your day with convenient picks from MocMart’s food and beverage range.',
        N'A balanced breakfast can start with oat granola, walnut milk, or apple juice. ST25 rice and wildflower honey are also favorites in many family kitchens.' + CHAR(10) + CHAR(10) +
        N'Check each product page for ingredients, pack sizes, and storage instructions.',
        '/resources/images/campaigns/farm-fresh.png', 'PUBLISHED', 0, SYSDATETIME(), SYSDATETIME());
END;
GO

UPDATE News
SET Title = N'Clean Food, Naturally Delicious',
    Summary = N'Discover carefully selected, naturally flavorful staples for convenient family meals.',
    Content = N'MocMart brings together carefully selected favorites for your everyday kitchen, from cold-pressed olive oil and wildflower honey to ST25 rice, roasted cashews, and oat granola.' + CHAR(10) + CHAR(10) +
              N'Visit each product page for details, pack sizes, and usage tips to help you choose what works for your family.'
WHERE ThumbnailURL = '/resources/images/campaigns/clean-food.png';

UPDATE News
SET Title = N'Wholesome Ingredients for the Vietnamese Kitchen',
    Summary = N'Bring familiar ingredients together for a more versatile kitchen and flavorful family meals.',
    Content = N'From olive oil, honey, and sea salt to ST25 rice, fermented soy sauce, and cashews, these pantry staples can support a variety of home-cooked meals.' + CHAR(10) + CHAR(10) +
              N'Explore our glass food-storage set to keep ingredients organized between meals.'
WHERE ThumbnailURL = '/resources/images/campaigns/vietnamese-kitchen.png';

UPDATE News
SET Title = N'Fresh Choices from the Farm, Every Day',
    Summary = N'Start your day with convenient picks from MocMart’s food and beverage range.',
    Content = N'A balanced breakfast can start with oat granola, walnut milk, or apple juice. ST25 rice and wildflower honey are also favorites in many family kitchens.' + CHAR(10) + CHAR(10) +
              N'Check each product page for ingredients, pack sizes, and storage instructions.'
WHERE ThumbnailURL = '/resources/images/campaigns/farm-fresh.png';

INSERT INTO Banner (CreatedBy, Title, ImageURL, LinkURL, DisplayOrder, StartDate, EndDate, IsActive)
SELECT 1, N'Clean Food, Naturally Delicious', n.ThumbnailURL,
       N'newsDetail.xhtml?newsId=' + CONVERT(NVARCHAR(12), n.NewsID), 8, NULL, NULL, 1
FROM News n
WHERE n.ThumbnailURL = '/resources/images/campaigns/clean-food.png'
  AND NOT EXISTS (SELECT 1 FROM Banner b WHERE b.ImageURL = n.ThumbnailURL);

INSERT INTO Banner (CreatedBy, Title, ImageURL, LinkURL, DisplayOrder, StartDate, EndDate, IsActive)
SELECT 1, N'Wholesome Ingredients for the Vietnamese Kitchen', n.ThumbnailURL,
       N'newsDetail.xhtml?newsId=' + CONVERT(NVARCHAR(12), n.NewsID), 9, NULL, NULL, 1
FROM News n
WHERE n.ThumbnailURL = '/resources/images/campaigns/vietnamese-kitchen.png'
  AND NOT EXISTS (SELECT 1 FROM Banner b WHERE b.ImageURL = n.ThumbnailURL);

INSERT INTO Banner (CreatedBy, Title, ImageURL, LinkURL, DisplayOrder, StartDate, EndDate, IsActive)
SELECT 1, N'Fresh Choices from the Farm, Every Day', n.ThumbnailURL,
       N'newsDetail.xhtml?newsId=' + CONVERT(NVARCHAR(12), n.NewsID), 10, NULL, NULL, 1
FROM News n
WHERE n.ThumbnailURL = '/resources/images/campaigns/farm-fresh.png'
  AND NOT EXISTS (SELECT 1 FROM Banner b WHERE b.ImageURL = n.ThumbnailURL);
GO

UPDATE Banner
SET Title = N'Clean Food, Naturally Delicious'
WHERE ImageURL = '/resources/images/campaigns/clean-food.png';

UPDATE Banner
SET Title = N'Wholesome Ingredients for the Vietnamese Kitchen'
WHERE ImageURL = '/resources/images/campaigns/vietnamese-kitchen.png';

UPDATE Banner
SET Title = N'Fresh Choices from the Farm, Every Day'
WHERE ImageURL = '/resources/images/campaigns/farm-fresh.png';
GO

UPDATE Products SET ProductName = N'Cold-Pressed Olive Oil' WHERE ProductName = N'Dầu Ô-liu Ép Lạnh';
UPDATE Products SET ProductName = N'Wildflower Honey' WHERE ProductName = N'Mật Ong Hoa Rừng';
UPDATE Products SET ProductName = N'ST25 Rice' WHERE ProductName = N'Gạo ST25';
UPDATE Products SET ProductName = N'Fine Sea Salt' WHERE ProductName = N'Muối Biển Tinh';
UPDATE Products SET ProductName = N'Salted Roasted Cashews' WHERE ProductName = N'Hạt Điều Rang Muối';
UPDATE Products SET ProductName = N'Naturally Fermented Soy Sauce' WHERE ProductName = N'Nước Tương Lên Men';
UPDATE Products SET ProductName = N'Oat Granola' WHERE ProductName = N'Granola Yến Mạch';
UPDATE Products SET ProductName = N'Apple Juice' WHERE ProductName = N'Nước Ép Táo';
UPDATE Products SET ProductName = N'Walnut Milk' WHERE ProductName = N'Sữa Hạt Óc Chó';
UPDATE Products SET ProductName = N'Glass Food Storage Set' WHERE ProductName = N'Bộ Hộp Thủy Tinh Đựng Thực Phẩm';
GO

INSERT INTO NewsProduct (NewsID, ProductID)
SELECT n.NewsID, p.ProductID
FROM (VALUES
    ('/resources/images/campaigns/clean-food.png', N'Cold-Pressed Olive Oil'),
    ('/resources/images/campaigns/clean-food.png', N'Wildflower Honey'),
    ('/resources/images/campaigns/clean-food.png', N'ST25 Rice'),
    ('/resources/images/campaigns/clean-food.png', N'Salted Roasted Cashews'),
    ('/resources/images/campaigns/clean-food.png', N'Oat Granola'),
    ('/resources/images/campaigns/vietnamese-kitchen.png', N'Cold-Pressed Olive Oil'),
    ('/resources/images/campaigns/vietnamese-kitchen.png', N'Wildflower Honey'),
    ('/resources/images/campaigns/vietnamese-kitchen.png', N'ST25 Rice'),
    ('/resources/images/campaigns/vietnamese-kitchen.png', N'Fine Sea Salt'),
    ('/resources/images/campaigns/vietnamese-kitchen.png', N'Naturally Fermented Soy Sauce'),
    ('/resources/images/campaigns/vietnamese-kitchen.png', N'Salted Roasted Cashews'),
    ('/resources/images/campaigns/vietnamese-kitchen.png', N'Glass Food Storage Set'),
    ('/resources/images/campaigns/farm-fresh.png', N'Oat Granola'),
    ('/resources/images/campaigns/farm-fresh.png', N'Walnut Milk'),
    ('/resources/images/campaigns/farm-fresh.png', N'Apple Juice'),
    ('/resources/images/campaigns/farm-fresh.png', N'ST25 Rice'),
    ('/resources/images/campaigns/farm-fresh.png', N'Wildflower Honey')
) AS linked(ThumbnailURL, ProductName)
JOIN News n ON n.ThumbnailURL = linked.ThumbnailURL
JOIN Products p ON p.ProductName = linked.ProductName
WHERE NOT EXISTS (
    SELECT 1
    FROM NewsProduct np
    WHERE np.NewsID = n.NewsID AND np.ProductID = p.ProductID
);
GO
