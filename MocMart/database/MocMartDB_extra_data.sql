/* Run once after MocMartDB_v13-v3.sql or MocMartDB_final.sql. */
USE MocMartDB;
GO
INSERT INTO Banner (CreatedBy, Title, ImageURL, LinkURL, DisplayOrder, StartDate, EndDate, IsActive) VALUES
  (1, N'Pantry Staples',      '/resources/images/banners/b04.jpg', 'shop.xhtml', 4, NULL, NULL, 1),
  (1, N'Tea & Coffee Corner', '/resources/images/banners/b05.jpg', 'shop.xhtml', 5, NULL, NULL, 1),
  (1, N'Health Counter',      '/resources/images/banners/b06.jpg', 'shop.xhtml', 6, NULL, NULL, 1),
  (1, N'Home Essentials',     '/resources/images/banners/b07.jpg', 'shop.xhtml', 7, NULL, NULL, 1);
GO
UPDATE Banner SET Title = N'December Offers - Fresh Produce from Can Tho' WHERE ImageURL = 'images/banners/b01.jpg';
UPDATE Banner SET Title = N'New Arrivals'                                  WHERE ImageURL = 'images/banners/b02.jpg';
UPDATE Banner SET Title = N'Healthy Living with MocMart'                   WHERE ImageURL = 'images/banners/b03.jpg';
GO
UPDATE News SET ThumbnailURL = '/resources/images/news/n01.jpg' WHERE ThumbnailURL = 'images/news/n01.jpg';
UPDATE News SET ThumbnailURL = '/resources/images/news/n02.jpg' WHERE ThumbnailURL = 'images/news/n02.jpg';
GO
INSERT INTO News (CreatedBy, Title, Summary, Content, ThumbnailURL, Status, ViewCount, CreatedAt, PublishedAt) VALUES
  (1, N'Healthy Living Tips: Everyday Care Essentials',
   N'A quick look at the vitamins, masks and hygiene products in our Health category.',
   N'Our Health counter brings together everyday care essentials: Vitamin C 500mg, Omega-3 fish oil, zinc tablets, 4-layer medical masks, a digital thermometer and hand sanitizer.' + CHAR(10) + CHAR(10) + N'Each product page lists its uses, how to use it and how to store it. Visit MocMart to see the full range.',
   '/resources/images/news/n03.jpg', 'PUBLISHED', 0, '2026-12-05 09:00:00', '2026-12-05 09:30:00'),
  (1, N'Kitchen Essentials for Every Home',
   N'Cookware and storage picks from our Home category.',
   N'Our Home category includes a stainless-steel insulated bottle, a 3-piece glass food-storage set, a 3-piece kitchen knife set and a bamboo cutting board.' + CHAR(10) + CHAR(10) + N'Browse the Home category at MocMart to find the right tools for your kitchen.',
   '/resources/images/news/n04.jpg', 'PUBLISHED', 0, '2026-12-08 10:00:00', '2026-12-08 10:20:00');
GO
-- Link products to the new articles (IDs from the sample data: 17,18,19,20,21,23 = health; 25,26,27,28 = home)
DECLARE @n3 INT = (SELECT NewsID FROM News WHERE ThumbnailURL = '/resources/images/news/n03.jpg');
DECLARE @n4 INT = (SELECT NewsID FROM News WHERE ThumbnailURL = '/resources/images/news/n04.jpg');
INSERT INTO NewsProduct (NewsID, ProductID) VALUES
  (@n3,17),(@n3,18),(@n3,19),(@n3,20),(@n3,21),(@n3,23),
  (@n4,25),(@n4,26),(@n4,27),(@n4,28);
GO
