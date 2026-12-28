/* ============================================================================
   MocMartDB - Online Supermarket System (MộcMart) - Nâng cấp ProductPromotion (1-N) [Bản đã sửa]
   - Giữ nguyên toàn bộ cấu trúc 23 bảng để tương thích ER v13 & mã nguồn hiện có.
   - Sửa dữ liệu mẫu bị lệch: Orders #1 (880.000đ), Orders #8 (450.000đ), Voucher WELCOME10 (UsedCount = 1).
   - Siết chặt các ràng buộc CHECK (CreditCardExpiry 01..12, Voucher, Review, Salary,
     ShiftRegistration, LoginLog, ChatSession, Orders) & khóa ngoại ghép FK_Review_OrderDetail.
   - Bổ sung Trigger TR_ProductPromotion_PreventOverlap (chặn trùng lịch khuyến mãi active)
     và TR_Review_ValidateUser (đảm bảo Review.UserID trùng Orders.UserID).
   - Lưu ý: Giữ 4 cột Promo legacy trong Products, tên cột Unit_Cost (giá bán lẻ) và
     SHA-256 hex cho dữ liệu demo; khi lên production nên bỏ cột legacy và dùng bcrypt/Argon2.
   ============================================================================ */

USE master;
GO
IF DB_ID(N'MocMartDB') IS NOT NULL
BEGIN
    ALTER DATABASE MocMartDB SET SINGLE_USER WITH ROLLBACK IMMEDIATE;
    DROP DATABASE MocMartDB;
END
GO
CREATE DATABASE MocMartDB;
GO
USE MocMartDB;
GO

-- ============================================================================
-- PHẦN 1: CẤU TRÚC CÁC BẢNG
-- ============================================================================

-- 1. [User]: Quản lý tất cả tài khoản (Admin, Staff, Customer)
CREATE TABLE [User] (
    UserID             INT IDENTITY(1,1) PRIMARY KEY,
    Username           NVARCHAR(50)  NOT NULL UNIQUE,
    PasswordHash       VARCHAR(64)   NOT NULL,
    Role               NVARCHAR(20)  NOT NULL CHECK (Role IN (N'Admin', N'Staff', N'Customer')),
    Email              NVARCHAR(100) NOT NULL UNIQUE,
    IsActive           BIT           NOT NULL DEFAULT 1,
    CreatedAt          DATETIME2     NOT NULL DEFAULT SYSDATETIME(),
    MustChangePassword BIT           NOT NULL DEFAULT 0,
    FirstName          NVARCHAR(50)  NULL,
    MiddleName         NVARCHAR(50)  NULL,
    LastName           NVARCHAR(50)  NULL,
    FullName           NVARCHAR(100) NULL,
    Street             NVARCHAR(150) NULL,
    City               NVARCHAR(100) NULL,
    State              NVARCHAR(100) NULL,
    Country            NVARCHAR(100) NULL DEFAULT N'Việt Nam',
    HomePhone          VARCHAR(15)   NULL,
    Mobile             VARCHAR(15)   NULL,
    Phone              VARCHAR(15)   NULL,
    CreditCardNumber   VARCHAR(19)   NULL, -- Lưu dạng che số: **** **** **** 1234 (không lưu CVV)
    CreditCardExpiry   CHAR(5)       NULL CONSTRAINT CK_User_CreditCardExpiry CHECK (
        CreditCardExpiry IS NULL
        OR CreditCardExpiry LIKE '0[1-9]/[0-9][0-9]'
        OR CreditCardExpiry LIKE '1[0-2]/[0-9][0-9]'
    ),
    Position           NVARCHAR(50)  NULL,
    HourlyRate         DECIMAL(12,0) NOT NULL DEFAULT 0 CHECK (HourlyRate >= 0),
    OvertimePenalty    DECIMAL(12,0) NOT NULL DEFAULT 0 CHECK (OvertimePenalty >= 0),
    HireDate           DATE          NULL,

    CONSTRAINT CK_User_CustomerRequired CHECK (
        Role <> N'Customer' OR (FirstName IS NOT NULL AND LastName IS NOT NULL AND Mobile IS NOT NULL)
    ),
    CONSTRAINT CK_User_StaffRequired CHECK (
        Role <> N'Staff' OR (FullName IS NOT NULL)
    )
);
GO

-- 2. Category: Danh mục sản phẩm
CREATE TABLE Category (
    CategoryID   INT IDENTITY(1,1) PRIMARY KEY,
    CategoryName NVARCHAR(100) NOT NULL UNIQUE
);
GO

-- 3. Brand: Thương hiệu sản phẩm
CREATE TABLE Brand (
    BrandID   INT IDENTITY(1,1) PRIMARY KEY,
    BrandName NVARCHAR(100) NOT NULL UNIQUE
);
GO

-- 4. Products: Sản phẩm (giữ nguyên cấu trúc cột, khuyến mãi chính quản lý ở ProductPromotion)
CREATE TABLE Products (
    ProductID       INT IDENTITY(1,1) PRIMARY KEY,
    CategoryID      INT            NOT NULL REFERENCES Category(CategoryID),
    BrandID         INT            NOT NULL REFERENCES Brand(BrandID),
    ProductName     NVARCHAR(150)  NOT NULL,
    Unit            NVARCHAR(50)   NOT NULL,
    Quantity        INT            NOT NULL DEFAULT 0 CHECK (Quantity >= 0),
    Unit_Cost       DECIMAL(12,0)  NOT NULL CHECK (Unit_Cost >= 0), -- Giá bán lẻ (giữ tên Unit_Cost để tương thích ER/code)
    Total_Amount    AS (CAST(Quantity AS DECIMAL(18,0)) * Unit_Cost) PERSISTED,
    Description     NVARCHAR(2000) NULL,
    ImageURL        VARCHAR(255)   NULL,
    IsActive        BIT            NOT NULL DEFAULT 1,
    CreatedAt       DATETIME2      NOT NULL DEFAULT SYSDATETIME(),
    PromoType       VARCHAR(20)    NULL, -- Cột legacy (NULL khi dùng ProductPromotion làm nguồn chính)
    DiscountPercent INT            NULL,
    PromoStart      DATE           NULL,
    PromoEnd        DATE           NULL,

    CONSTRAINT CK_Products_Promo CHECK (
        (PromoType IS NULL AND DiscountPercent IS NULL AND PromoStart IS NULL AND PromoEnd IS NULL)
        OR (PromoType = 'DISCOUNT' AND DiscountPercent BETWEEN 1 AND 90
            AND PromoStart IS NOT NULL AND PromoEnd IS NOT NULL AND PromoEnd >= PromoStart)
        OR (PromoType = 'BUY1GET1' AND DiscountPercent IS NULL
            AND PromoStart IS NOT NULL AND PromoEnd IS NOT NULL AND PromoEnd >= PromoStart)
    )
);
GO

-- 4b. ProductPromotion: Lịch sử khuyến mãi theo đợt (1-N với Products)
CREATE TABLE ProductPromotion (
    PromoID         INT IDENTITY(1,1) PRIMARY KEY,
    ProductID       INT         NOT NULL REFERENCES Products(ProductID) ON DELETE CASCADE,
    PromoType       VARCHAR(20) NOT NULL, -- 'DISCOUNT' | 'BUY1GET1'
    DiscountPercent INT         NULL,
    PromoStart      DATE        NOT NULL,
    PromoEnd        DATE        NOT NULL,
    IsActive        BIT         NOT NULL DEFAULT 1,
    CreatedAt       DATETIME2   NOT NULL DEFAULT SYSDATETIME(),

    CONSTRAINT CK_ProductPromotion_Dates CHECK (PromoEnd >= PromoStart),
    CONSTRAINT CK_ProductPromotion_Type CHECK (
        (PromoType = 'DISCOUNT' AND DiscountPercent BETWEEN 1 AND 90)
        OR (PromoType = 'BUY1GET1' AND DiscountPercent IS NULL)
    )
);
GO

-- 5. Wishlist: Danh sách sản phẩm yêu thích của khách hàng
CREATE TABLE Wishlist (
    WishlistID INT IDENTITY(1,1) PRIMARY KEY,
    UserID     INT       NOT NULL REFERENCES [User](UserID),
    ProductID  INT       NOT NULL REFERENCES Products(ProductID) ON DELETE CASCADE,
    CreatedAt  DATETIME2 NOT NULL DEFAULT SYSDATETIME(),
    CONSTRAINT UQ_Wishlist UNIQUE (UserID, ProductID)
);
GO

-- ShoppingCartItem: Lưu giỏ hàng tạm theo tài khoản
CREATE TABLE ShoppingCartItem (
    CartItemID INT IDENTITY(1,1) PRIMARY KEY,
    UserID     INT       NOT NULL REFERENCES [User](UserID) ON DELETE CASCADE,
    ProductID  INT       NOT NULL REFERENCES Products(ProductID) ON DELETE CASCADE,
    Quantity   INT       NOT NULL CHECK (Quantity > 0),
    UpdatedAt  DATETIME2 NOT NULL DEFAULT SYSDATETIME(),
    CONSTRAINT UQ_ShoppingCartItem_User_Product UNIQUE (UserID, ProductID)
);
GO

-- 6. Voucher: Mã giảm giá áp dụng khi thanh toán
CREATE TABLE Voucher (
    VoucherID         INT IDENTITY(1,1) PRIMARY KEY,
    Code              VARCHAR(30)   NOT NULL UNIQUE,
    Description       NVARCHAR(200) NULL,
    DiscountType      VARCHAR(10)   NOT NULL CHECK (DiscountType IN ('PERCENT', 'AMOUNT')),
    DiscountValue     DECIMAL(12,0) NOT NULL,
    MinOrderAmount    DECIMAL(12,0) NOT NULL DEFAULT 0 CHECK (MinOrderAmount >= 0),
    MaxDiscountAmount DECIMAL(12,0) NULL CHECK (MaxDiscountAmount IS NULL OR MaxDiscountAmount > 0),
    StartDate         DATE          NOT NULL,
    EndDate           DATE          NOT NULL,
    UsageLimit        INT           NULL CHECK (UsageLimit IS NULL OR UsageLimit > 0),
    UsagePerCustomer  INT           NULL CHECK (UsagePerCustomer IS NULL OR UsagePerCustomer > 0),
    UsedCount         INT           NOT NULL DEFAULT 0 CHECK (UsedCount >= 0),
    IsActive          BIT           NOT NULL DEFAULT 1,
    CONSTRAINT CK_Voucher_Dates CHECK (EndDate >= StartDate),
    CONSTRAINT CK_Voucher_Type CHECK (
        (DiscountType = 'PERCENT' AND DiscountValue BETWEEN 1 AND 100)
        OR (DiscountType = 'AMOUNT' AND DiscountValue > 0 AND MaxDiscountAmount IS NULL)
    ),
    CONSTRAINT CK_Voucher_UsedLimit CHECK (UsageLimit IS NULL OR UsedCount <= UsageLimit)
);
GO

-- 7. VoucherProduct: Giới hạn voucher cho danh sách sản phẩm cụ thể
CREATE TABLE VoucherProduct (
    VoucherID INT NOT NULL REFERENCES Voucher(VoucherID) ON DELETE CASCADE,
    ProductID INT NOT NULL REFERENCES Products(ProductID) ON DELETE CASCADE,
    PRIMARY KEY (VoucherID, ProductID)
);
GO

-- 8. Orders: Đơn hàng & Thông tin hóa đơn tích hợp (đã gộp Bill)
CREATE TABLE Orders (
    OrderID             INT IDENTITY(1,1) PRIMARY KEY,
    UserID              INT           NOT NULL REFERENCES [User](UserID),
    VoucherID           INT           NULL REFERENCES Voucher(VoucherID),
    DateOfPurchase      DATETIME2     NOT NULL DEFAULT SYSDATETIME(),
    Amount              DECIMAL(14,0) NOT NULL CHECK (Amount >= 0),
    Status              VARCHAR(20)   NOT NULL DEFAULT 'PENDING'
                        CHECK (Status IN ('PENDING','PREPARING','SHIPPING','DELIVERED',
                                          'COMPLETED','REJECTED','CANCEL_REQUESTED','REFUSE_REQUESTED',
                                          'REFUND_PENDING','CANCELLED','RETURNED')),
    PaymentMethod       VARCHAR(10)   NOT NULL CHECK (PaymentMethod IN ('QR','CARD','CASH')),
    PaymentStatus       VARCHAR(15)   NOT NULL DEFAULT 'UNPAID'
                        CHECK (PaymentStatus IN ('UNPAID','PAID','REFUND_PENDING','REFUNDED')),
    RefundedAt          DATETIME2     NULL,
    ShippingMethod      VARCHAR(20)   NOT NULL CHECK (ShippingMethod IN ('EXPRESS','FAST','STANDARD')),
    ShippingFee         DECIMAL(12,0) NOT NULL DEFAULT 0 CHECK (ShippingFee >= 0),
    ShippingAddress     NVARCHAR(250) NOT NULL,
    ReceiverPhone       VARCHAR(15)   NOT NULL,
    VoucherDiscount     DECIMAL(12,0) NOT NULL DEFAULT 0 CHECK (VoucherDiscount >= 0),
    RejectReason        NVARCHAR(200) NULL,
    CancelReason        NVARCHAR(200) NULL,
    RefuseReason        NVARCHAR(200) NULL,
    RefundBank          NVARCHAR(100) NULL,
    RefundAccountNumber VARCHAR(30)   NULL,
    RefundAccountName   NVARCHAR(100) NULL,
    CreditCardNumber    VARCHAR(19)   NULL,
    CreditCardExpiry    CHAR(5)       NULL,
    BillDate            DATETIME2     NOT NULL DEFAULT SYSDATETIME(),

    CONSTRAINT CK_Orders_CreditCardExpiry CHECK (
        CreditCardExpiry IS NULL
        OR CreditCardExpiry LIKE '0[1-9]/[0-9][0-9]'
        OR CreditCardExpiry LIKE '1[0-2]/[0-9][0-9]'
    ),
    CONSTRAINT CK_Orders_Reason CHECK (
        (Status <> 'REJECTED'         OR RejectReason IS NOT NULL) AND
        (Status <> 'CANCEL_REQUESTED' OR CancelReason IS NOT NULL) AND
        (Status <> 'CANCELLED'        OR CancelReason IS NOT NULL) AND
        (Status <> 'REFUSE_REQUESTED' OR RefuseReason IS NOT NULL)
    ),
    CONSTRAINT CK_Orders_Refund CHECK (PaymentStatus <> 'REFUNDED' OR RefundedAt IS NOT NULL)
);
GO

-- 9. OrderDetail: Chi tiết từng sản phẩm trong đơn hàng
CREATE TABLE OrderDetail (
    OrderID   INT           NOT NULL REFERENCES Orders(OrderID),
    ProductID INT           NOT NULL REFERENCES Products(ProductID),
    Quantity  INT           NOT NULL CHECK (Quantity > 0),
    FreeQty   INT           NOT NULL DEFAULT 0 CHECK (FreeQty >= 0),
    UnitPrice DECIMAL(12,0) NOT NULL CHECK (UnitPrice >= 0),
    PRIMARY KEY (OrderID, ProductID)
);
GO

-- 10. ReplyTemplate: Mẫu câu trả lời nhanh cho đánh giá
CREATE TABLE ReplyTemplate (
    TemplateID INT IDENTITY(1,1) PRIMARY KEY,
    CreatedBy  INT           NOT NULL REFERENCES [User](UserID),
    Title      NVARCHAR(100) NOT NULL,
    Content    NVARCHAR(500) NOT NULL,
    CreatedAt  DATETIME2     NOT NULL DEFAULT SYSDATETIME(),
    UpdatedAt  DATETIME2     NULL
);
GO

-- 11. Review: Đánh giá, kiểm duyệt & phản hồi cửa hàng
CREATE TABLE Review (
    ReviewID         INT IDENTITY(1,1) PRIMARY KEY,
    OrderID          INT           NOT NULL,
    ProductID        INT           NOT NULL,
    UserID           INT           NOT NULL REFERENCES [User](UserID),
    ModeratedBy      INT           NULL REFERENCES [User](UserID),
    RepliedBy        INT           NULL REFERENCES [User](UserID),
    TemplateID       INT           NULL REFERENCES ReplyTemplate(TemplateID),
    Rating           INT           NOT NULL CHECK (Rating BETWEEN 1 AND 5),
    Comment          NVARCHAR(500) NULL,
    QuickTags        NVARCHAR(200) NULL,
    Status           VARCHAR(10)   NOT NULL DEFAULT 'PENDING'
                     CHECK (Status IN ('PENDING','APPROVED','REJECTED')),
    CreatedAt        DATETIME2     NOT NULL DEFAULT SYSDATETIME(),
    ModeratedAt      DATETIME2     NULL,
    ModerationReason NVARCHAR(200) NULL,
    ReplyContent     NVARCHAR(500) NULL,
    RepliedAt        DATETIME2     NULL,
    CONSTRAINT UQ_Review UNIQUE (OrderID, ProductID),
    CONSTRAINT FK_Review_OrderDetail FOREIGN KEY (OrderID, ProductID) REFERENCES OrderDetail(OrderID, ProductID),
    CONSTRAINT CK_Review_Moderation CHECK (
        Status = 'PENDING' OR (ModeratedBy IS NOT NULL AND ModeratedAt IS NOT NULL)
    ),
    CONSTRAINT CK_Review_Reply CHECK (
        ReplyContent IS NULL OR (RepliedBy IS NOT NULL AND RepliedAt IS NOT NULL)
    )
);
GO

-- 12. Shift: Danh mục ca làm việc mẫu
CREATE TABLE Shift (
    ShiftID   INT IDENTITY(1,1) PRIMARY KEY,
    ShiftName NVARCHAR(50) NOT NULL,
    StartTime TIME         NOT NULL,
    EndTime   TIME         NOT NULL,
    IsActive  BIT          NOT NULL DEFAULT 1,
    CONSTRAINT CK_Shift_Time CHECK (EndTime > StartTime)
);
GO

-- 13. ShiftRegistration: Phân công / đăng ký ca làm việc theo ngày
CREATE TABLE ShiftRegistration (
    RegistrationID INT IDENTITY(1,1) PRIMARY KEY,
    UserID         INT           NOT NULL REFERENCES [User](UserID),
    ShiftID        INT           NOT NULL REFERENCES Shift(ShiftID),
    ReviewedBy     INT           NULL REFERENCES [User](UserID),
    WorkDate       DATE          NOT NULL,
    Status         VARCHAR(10)   NOT NULL DEFAULT 'PENDING'
                   CHECK (Status IN ('PENDING','APPROVED','REJECTED')),
    RegisteredAt   DATETIME2     NOT NULL DEFAULT SYSDATETIME(),
    ReviewedAt     DATETIME2     NULL,
    RejectReason   NVARCHAR(200) NULL,
    CONSTRAINT UQ_ShiftUserDate UNIQUE (UserID, ShiftID, WorkDate),
    CONSTRAINT CK_ShiftReg_Reviewed CHECK (
        Status = 'PENDING' OR (ReviewedBy IS NOT NULL AND ReviewedAt IS NOT NULL)
    )
);
GO

-- 14. Salary: Bảng lương tháng của nhân viên
CREATE TABLE Salary (
    SalaryID      INT IDENTITY(1,1) PRIMARY KEY,
    UserID        INT           NOT NULL REFERENCES [User](UserID),
    ApprovedBy    INT           NULL REFERENCES [User](UserID),
    PayYear       SMALLINT      NOT NULL CHECK (PayYear BETWEEN 2000 AND 2100),
    PayMonth      TINYINT       NOT NULL CHECK (PayMonth BETWEEN 1 AND 12),
    TotalHours    DECIMAL(6,2)  NOT NULL DEFAULT 0 CHECK (TotalHours >= 0),
    OvertimeCount INT           NOT NULL DEFAULT 0 CHECK (OvertimeCount >= 0),
    HourlyRate    DECIMAL(12,0) NOT NULL CHECK (HourlyRate >= 0),
    Bonus         DECIMAL(12,0) NOT NULL DEFAULT 0 CHECK (Bonus >= 0),
    Deduction     DECIMAL(12,0) NOT NULL DEFAULT 0 CHECK (Deduction >= 0),
    BaseAmount    DECIMAL(14,0) NOT NULL CHECK (BaseAmount >= 0),
    NetAmount     DECIMAL(14,0) NOT NULL CHECK (NetAmount >= 0),
    Note          NVARCHAR(200) NULL,
    Status        VARCHAR(10)   NOT NULL DEFAULT 'DRAFT'
                  CHECK (Status IN ('DRAFT','APPROVED','PAID')),
    CreatedAt     DATETIME2     NOT NULL DEFAULT SYSDATETIME(),
    ApprovedAt    DATETIME2     NULL,
    PaidAt        DATETIME2     NULL,
    PaymentMethod VARCHAR(20)   NULL,
    CONSTRAINT UQ_Salary UNIQUE (UserID, PayYear, PayMonth),
    CONSTRAINT CK_Salary_Approved CHECK (
        Status = 'DRAFT' OR (ApprovedBy IS NOT NULL AND ApprovedAt IS NOT NULL)
    ),
    CONSTRAINT CK_Salary_Paid CHECK (
        Status <> 'PAID' OR (PaidAt IS NOT NULL AND PaymentMethod IS NOT NULL)
    )
);
GO

-- 15. LoginLog: Lịch sử đăng nhập / chấm công
CREATE TABLE LoginLog (
    LogID      INT IDENTITY(1,1) PRIMARY KEY,
    UserID     INT         NOT NULL REFERENCES [User](UserID),
    LoginTime  DATETIME2   NOT NULL DEFAULT SYSDATETIME(),
    LogoutTime DATETIME2   NULL,
    IPAddress  VARCHAR(45) NULL,
    IsOvertime BIT         NOT NULL DEFAULT 0,
    CONSTRAINT CK_LoginLog_Time CHECK (LogoutTime IS NULL OR LogoutTime >= LoginTime)
);
GO

-- 16. StaffActionLog: Nhật ký thao tác quản trị & nhân viên
CREATE TABLE StaffActionLog (
    ActionID    INT IDENTITY(1,1) PRIMARY KEY,
    UserID      INT           NOT NULL REFERENCES [User](UserID),
    ActionType  VARCHAR(30)   NOT NULL,
    TargetTable VARCHAR(30)   NULL,
    TargetID    INT           NULL,
    Detail      NVARCHAR(300) NULL,
    CreatedAt   DATETIME2     NOT NULL DEFAULT SYSDATETIME()
);
GO

-- 17. ChatSession: Phiên trò chuyện AI Chatbot
CREATE TABLE ChatSession (
    SessionID INT IDENTITY(1,1) PRIMARY KEY,
    UserID    INT         NULL REFERENCES [User](UserID), -- NULL nếu là Guest
    StartedAt DATETIME2   NOT NULL DEFAULT SYSDATETIME(),
    EndedAt   DATETIME2   NULL,
    Status    VARCHAR(20) NOT NULL DEFAULT 'ACTIVE' CHECK (Status IN ('ACTIVE','CLOSED')),
    CONSTRAINT CK_ChatSession_Time CHECK (EndedAt IS NULL OR EndedAt >= StartedAt),
    CONSTRAINT CK_ChatSession_Closed CHECK (Status <> 'CLOSED' OR EndedAt IS NOT NULL)
);
GO

-- 18. ChatMessage: Tin nhắn trong phiên chat
CREATE TABLE ChatMessage (
    MessageID      INT IDENTITY(1,1) PRIMARY KEY,
    SessionID      INT           NOT NULL REFERENCES ChatSession(SessionID),
    Sender         VARCHAR(20)   NOT NULL CHECK (Sender IN ('CUSTOMER','GUEST','BOT','STAFF')),
    MessageContent NVARCHAR(MAX) NOT NULL,
    SentAt         DATETIME2     NOT NULL DEFAULT SYSDATETIME()
);
GO

-- 19. Banner: Banner quảng cáo trang chủ
CREATE TABLE Banner (
    BannerID     INT IDENTITY(1,1) PRIMARY KEY,
    CreatedBy    INT           NOT NULL REFERENCES [User](UserID),
    Title        NVARCHAR(150) NOT NULL,
    ImageURL     VARCHAR(255)  NOT NULL,
    LinkURL      VARCHAR(255)  NULL,
    DisplayOrder INT           NOT NULL DEFAULT 0 CHECK (DisplayOrder >= 0),
    StartDate    DATE          NULL,
    EndDate      DATE          NULL,
    IsActive     BIT           NOT NULL DEFAULT 1,
    CreatedAt    DATETIME2     NOT NULL DEFAULT SYSDATETIME(),
    CONSTRAINT CK_Banner_Dates CHECK (EndDate IS NULL OR StartDate IS NULL OR EndDate >= StartDate)
);
GO

-- 20. News: Tin tức & Blog sản phẩm
CREATE TABLE News (
    NewsID       INT IDENTITY(1,1) PRIMARY KEY,
    CreatedBy    INT           NOT NULL REFERENCES [User](UserID),
    Title        NVARCHAR(200) NOT NULL,
    Summary      NVARCHAR(300) NULL,
    Content      NVARCHAR(MAX) NOT NULL,
    ThumbnailURL VARCHAR(255)  NULL,
    Status       VARCHAR(10)   NOT NULL DEFAULT 'DRAFT' CHECK (Status IN ('DRAFT','PUBLISHED')),
    ViewCount    INT           NOT NULL DEFAULT 0 CHECK (ViewCount >= 0),
    CreatedAt    DATETIME2     NOT NULL DEFAULT SYSDATETIME(),
    PublishedAt  DATETIME2     NULL,
    CONSTRAINT CK_News_Published CHECK (Status <> 'PUBLISHED' OR PublishedAt IS NOT NULL)
);
GO

-- 21. NewsProduct: Liên kết sản phẩm được nhắc đến trong bài viết
CREATE TABLE NewsProduct (
    NewsID    INT NOT NULL REFERENCES News(NewsID) ON DELETE CASCADE,
    ProductID INT NOT NULL REFERENCES Products(ProductID) ON DELETE CASCADE,
    PRIMARY KEY (NewsID, ProductID)
);
GO

-- ============================================================================
-- PHẦN 2: INDEXES, TRIGGERS, VIEWS & STORED PROCEDURES
-- ============================================================================

CREATE INDEX IX_User_Role_Active                     ON [User](Role, IsActive);
CREATE INDEX IX_Products_Category                    ON Products(CategoryID, IsActive);
CREATE INDEX IX_Products_Brand                       ON Products(BrandID, IsActive);
CREATE INDEX IX_ProductPromotion_Product_Active_Date ON ProductPromotion(ProductID, IsActive, PromoStart, PromoEnd);
CREATE INDEX IX_Orders_User_Date                     ON Orders(UserID, DateOfPurchase DESC);
CREATE INDEX IX_Orders_Status                        ON Orders(Status);
CREATE INDEX IX_Review_Product                       ON Review(ProductID, Status);
CREATE INDEX IX_ShiftReg_Date                        ON ShiftRegistration(WorkDate, UserID);
CREATE INDEX IX_LoginLog_User                        ON LoginLog(UserID, LoginTime);
CREATE INDEX IX_ChatMessage_Sess                     ON ChatMessage(SessionID);
CREATE INDEX IX_Banner_Order                         ON Banner(IsActive, DisplayOrder);
CREATE INDEX IX_News_Status                          ON News(Status, PublishedAt DESC);
GO

-- Trigger 1: Chặn 2 đợt khuyến mãi IsActive = 1 chồng lấn thời gian trên cùng 1 sản phẩm
CREATE TRIGGER TR_ProductPromotion_PreventOverlap
ON ProductPromotion
AFTER INSERT, UPDATE
AS
BEGIN
    SET NOCOUNT ON;
    IF EXISTS (
        SELECT 1
        FROM ProductPromotion p1
        JOIN inserted i
          ON i.ProductID = p1.ProductID
         AND i.IsActive = 1
         AND p1.IsActive = 1
         AND i.PromoID <> p1.PromoID
         AND i.PromoStart <= p1.PromoEnd
         AND i.PromoEnd >= p1.PromoStart
    )
    BEGIN
        ROLLBACK TRANSACTION;
        THROW 50001, N'Sản phẩm đã có đợt khuyến mãi đang hoạt động bị trùng thời gian.', 1;
    END;
END;
GO

-- Trigger 2: Đảm bảo người viết đánh giá (Review.UserID) trùng chủ đơn hàng (Orders.UserID)
CREATE TRIGGER TR_Review_ValidateUser
ON Review
AFTER INSERT, UPDATE
AS
BEGIN
    SET NOCOUNT ON;
    IF EXISTS (
        SELECT 1
        FROM inserted i
        JOIN Orders o ON o.OrderID = i.OrderID
        WHERE i.UserID <> o.UserID
    )
    BEGIN
        ROLLBACK TRANSACTION;
        THROW 50002, N'Người đánh giá (Review.UserID) phải trùng với chủ đơn hàng (Orders.UserID).', 1;
    END;
END;
GO

-- View 1: Danh sách sản phẩm đang hiển thị kèm khuyến mãi đang hiệu lực từ ProductPromotion
CREATE VIEW vw_ProductList AS
SELECT p.ProductID,
       p.ProductName,
       p.Unit,
       p.Description,
       p.Unit_Cost,
       p.Quantity,
       p.ImageURL,
       p.CreatedAt,
       c.CategoryID,
       c.CategoryName,
       b.BrandID,
       b.BrandName,
       ap.PromoID,
       ap.PromoType,
       CASE WHEN ap.PromoType = 'DISCOUNT' THEN ap.DiscountPercent END AS DiscountPercent,
       ap.PromoStart,
       ap.PromoEnd,
       CASE WHEN ap.PromoType = 'DISCOUNT'
            THEN ROUND(p.Unit_Cost * (100 - ap.DiscountPercent) / 100.0, -3)
            ELSE p.Unit_Cost END AS SalePrice,
       CASE WHEN p.Quantity = 0  THEN N'OUT_OF_STOCK'
            WHEN p.Quantity <= 10 THEN N'LOW_STOCK'
            ELSE N'IN_STOCK' END AS StockStatus,
       CASE WHEN p.Quantity <= 10 THEN 1 ELSE 0 END AS IsLowStock
FROM Products p
JOIN Category c ON c.CategoryID = p.CategoryID
JOIN Brand b    ON b.BrandID = p.BrandID
OUTER APPLY (
    SELECT TOP 1 pp.PromoID, pp.PromoType, pp.DiscountPercent, pp.PromoStart, pp.PromoEnd
    FROM ProductPromotion pp
    WHERE pp.ProductID = p.ProductID
      AND pp.IsActive = 1
      AND CAST(GETDATE() AS DATE) BETWEEN pp.PromoStart AND pp.PromoEnd
    ORDER BY pp.PromoID DESC
) ap
WHERE p.IsActive = 1;
GO

-- View 2: Cung cấp danh mục & khoảng giá thật trong DB cho tính năng AI Auto-Fill
CREATE VIEW vw_AI_CategoryPriceContext AS
SELECT c.CategoryID,
       c.CategoryName,
       COUNT(p.ProductID) AS ProductCount,
       ISNULL(MIN(p.Unit_Cost), 0) AS MinPrice,
       ISNULL(MAX(p.Unit_Cost), 0) AS MaxPrice,
       ISNULL(CAST(ROUND(AVG(CAST(p.Unit_Cost AS FLOAT)), -3) AS DECIMAL(12,0)), 0) AS AvgPrice
FROM Category c
LEFT JOIN Products p ON p.CategoryID = c.CategoryID AND p.IsActive = 1
GROUP BY c.CategoryID, c.CategoryName;
GO

-- Stored Procedure: Lấy dữ liệu ngữ cảnh Categories & Brands cho AI Auto-Fill
CREATE PROCEDURE sp_GetAIProductContext
AS
BEGIN
    SET NOCOUNT ON;
    SELECT CategoryID, CategoryName, ProductCount, MinPrice, MaxPrice, AvgPrice
    FROM vw_AI_CategoryPriceContext
    ORDER BY CategoryID;

    SELECT BrandID, BrandName
    FROM Brand
    ORDER BY BrandName;
END;
GO

-- ============================================================================
-- PHẦN 3: DỮ LIỆU MẪU ĐẦY ĐỦ
-- Mật khẩu mẫu (SHA-256 hex):
--   admin / admin@123
--   an, bich, cuong, dung, ha / Cust@123
--   staff1, staff2, staff3 / Staff@123
-- ============================================================================

-- 1. [User] (1 Admin, 5 Customers -> UserID 2..6, 3 Staff -> UserID 7..9)
INSERT INTO [User] (
    Username, PasswordHash, Role, Email, IsActive, MustChangePassword,
    FirstName, MiddleName, LastName, FullName,
    Street, City, State, Country, HomePhone, Mobile, Phone,
    CreditCardNumber, CreditCardExpiry, Position, HourlyRate, OvertimePenalty, HireDate
) VALUES
  (N'admin', '7676aaafb027c825bd9abab78b234070e702752f625b752e55e55b48e607e358', N'Admin', N'admin@mocmart.vn', 1, 0,
   NULL, NULL, NULL, N'Quản Trị Viên MộcMart',
   NULL, NULL, NULL, N'Việt Nam', NULL, NULL, '02923800001',
   NULL, NULL, N'System Admin', 0, 0, '2026-01-01'),

  (N'an', 'fdbc47b1032a13a7454dc35d278281d08508f507d49195fac71689d2eb08a534', N'Customer', N'an.nguyen@example.com', 1, 0,
   N'An', N'Văn', N'Nguyễn', NULL,
   N'12 Lê Lợi', N'Quận Ninh Kiều', N'TP. Cần Thơ', N'Việt Nam', '02923900001', '0901000001', NULL,
   '**** **** **** 4242', '12/28', NULL, 0, 0, NULL),

  (N'bich', 'fdbc47b1032a13a7454dc35d278281d08508f507d49195fac71689d2eb08a534', N'Customer', N'bich.tran@example.com', 1, 0,
   N'Bích', N'Thị', N'Trần', NULL,
   N'45 Hai Bà Trưng', N'Quận 3', N'TP. Hồ Chí Minh', N'Việt Nam', NULL, '0901000002', NULL,
   '**** **** **** 1111', '09/27', NULL, 0, 0, NULL),

  (N'cuong', 'fdbc47b1032a13a7454dc35d278281d08508f507d49195fac71689d2eb08a534', N'Customer', N'cuong.le@example.com', 1, 0,
   N'Cường', N'Hoàng', N'Lê', NULL,
   N'78 Nguyễn Trãi', N'Quận 5', N'TP. Hồ Chí Minh', N'Việt Nam', NULL, '0901000003', NULL,
   '**** **** **** 0005', '03/29', NULL, 0, 0, NULL),

  (N'dung', 'fdbc47b1032a13a7454dc35d278281d08508f507d49195fac71689d2eb08a534', N'Customer', N'dung.pham@example.com', 1, 0,
   N'Dũng', N'Minh', N'Phạm', NULL,
   N'23 Võ Văn Tần', N'Quận 3', N'TP. Hồ Chí Minh', N'Việt Nam', '02839000004', '0901000004', NULL,
   '**** **** **** 1234', '06/28', NULL, 0, 0, NULL),

  (N'ha', 'fdbc47b1032a13a7454dc35d278281d08508f507d49195fac71689d2eb08a534', N'Customer', N'ha.vo@example.com', 1, 0,
   N'Hà', N'Thanh', N'Võ', NULL,
   N'90 Đường 30/4', N'Quận Ninh Kiều', N'TP. Cần Thơ', N'Việt Nam', NULL, '0901000005', NULL,
   '**** **** **** 9876', '01/30', NULL, 0, 0, NULL),

  (N'staff1', 'dfd48f36338aa36228ebb9e204bba6b4e18db0b623e25c458901edc831fb18e9', N'Staff', N'staff1@mocmart.vn', 1, 0,
   NULL, NULL, NULL, N'Nguyễn Hoài Nam',
   NULL, NULL, NULL, N'Việt Nam', NULL, NULL, '0902000001',
   NULL, NULL, N'Order Specialist', 28000, 20000, '2026-03-01'),

  (N'staff2', 'dfd48f36338aa36228ebb9e204bba6b4e18db0b623e25c458901edc831fb18e9', N'Staff', N'staff2@mocmart.vn', 1, 0,
   NULL, NULL, NULL, N'Trần Minh Châu',
   NULL, NULL, NULL, N'Việt Nam', NULL, NULL, '0902000002',
   NULL, NULL, N'Store Coordinator', 30000, 20000, '2026-06-15'),

  (N'staff3', 'dfd48f36338aa36228ebb9e204bba6b4e18db0b623e25c458901edc831fb18e9', N'Staff', N'staff3@mocmart.vn', 1, 1,
   NULL, NULL, NULL, N'Lê Bảo Ngọc',
   NULL, NULL, NULL, N'Việt Nam', NULL, NULL, '0902000003',
   NULL, NULL, N'Customer Support', 27000, 20000, '2026-09-01');
GO

-- 2. Category (4 danh mục chuẩn)
INSERT INTO Category (CategoryName) VALUES
  (N'Thực phẩm'),
  (N'Đồ uống & Trà'),
  (N'Sức khỏe (Quầy dược)'),
  (N'Gia dụng');
GO

-- 3. Brand (13 thương hiệu)
INSERT INTO Brand (BrandName) VALUES
  (N'Mộc Nhiên'),
  (N'Olivoilà'),
  (N'Hạt Vàng'),
  (N'Biển Xanh'),
  (N'Cầu Đất Farm'),
  (N'Uji Reserve'),
  (N'Trà Tân Cương'),
  (N'Vườn Xanh'),
  (N'Vitalife'),
  (N'Botanica'),
  (N'Nhà Tinh'),
  (N'Bếp Việt'),
  (N'Fellow');
GO

-- 4. Products (32 sản phẩm mẫu - các cột Promo legacy để NULL vì đã chuyển sang ProductPromotion)
INSERT INTO Products (CategoryID, BrandID, ProductName, Unit, Quantity, Unit_Cost, Description, ImageURL) VALUES
  (1,2,N'Cold-Pressed Olive Oil',N'Chai 500ml',19,340000,N'Công dụng: Bổ sung chất béo không bão hòa tốt cho tim mạch. Cách dùng: Trộn salad hoặc nấu ở nhiệt độ vừa. Bảo quản: Nơi khô ráo, tránh ánh nắng trực tiếp.','images/products/p01.jpg'),
  (1,1,N'Wildflower Honey',N'Hũ 380g',45,190000,N'Công dụng: Tăng đề kháng, làm dịu cổ họng và tạo ngọt tự nhiên. Cách dùng: Pha 1-2 thìa với nước ấm mỗi sáng. Bảo quản: Đậy kín nắp ở nhiệt độ phòng.','images/products/p02.jpg'),
  (1,3,N'ST25 Rice',N'Túi 5kg',120,120000,N'Công dụng: Cung cấp tinh bột thơm dẻo, giàu dinh dưỡng cho bữa cơm gia đình. Cách dùng: Vo nhẹ 1 lần, nấu tỷ lệ 1 gạo : 1.1 nước. Bảo quản: Nơi thoáng mát, tránh ẩm mốc.','images/products/p03.jpg'),
  (1,4,N'Fine Sea Salt',N'Hũ 500g',85,25000,N'Công dụng: Bổ sung khoáng chất tự nhiên và cân bằng vị giác món ăn. Cách dùng: Dùng nêm nấu trực tiếp hoặc pha nước muối súc miệng. Bảo quản: Đậy kín nắp sau khi dùng.','images/products/p04.jpg'),
  (1,3,N'Salted Roasted Cashews',N'Hộp 500g',60,145000,N'Công dụng: Cung cấp protein thực vật và năng lượng lành mạnh. Cách dùng: Ăn trực tiếp như món ăn vặt. Bảo quản: Đóng kín hộp để giữ độ giòn.','images/products/p05.jpg'),
  (1,1,N'Naturally Fermented Soy Sauce',N'Chai 500ml',80,38000,N'Công dụng: Tạo hương vị đậm đà tự nhiên từ đậu nành lên men. Cách dùng: Dùng chấm trực tiếp hoặc tẩm ướp món kho. Bảo quản: Nơi khô mát, đậy kín nắp.','images/products/p06.jpg'),
  (1,3,N'Mì Gạo Lứt',N'Gói 500g',7,42000,N'Công dụng: Giàu chất xơ, hỗ trợ tiêu hóa và kiểm soát cân nặng. Cách dùng: Luộc trong nước sôi 4-5 phút rồi xả nước lạnh. Bảo quản: Nơi khô ráo, tránh côn trùng.','images/products/p07.jpg'),
  (1,3,N'Oat Granola',N'Túi 400g',52,98000,N'Công dụng: Bữa sáng nhanh gọn giàu chất xơ và hạt dinh dưỡng. Cách dùng: Ăn kèm sữa chua, sữa tươi hoặc trái cây. Bảo quản: Kéo kín miệng túi zip sau khi mở.','images/products/p08.jpg'),
  (2,5,N'Cà phê Arabica Rang Mộc',N'Túi 250g',32,215000,N'Công dụng: Giúp tỉnh táo, hương thơm thanh tao hậu vị chua nhẹ. Cách dùng: Pha phin hoặc pha máy ở 92-95°C. Bảo quản: Túi van một chiều, tránh nơi ẩm.','images/products/p09.jpg'),
  (2,6,N'Trà Matcha Nghi Lễ',N'Hộp thiếc 50g',4,420000,N'Công dụng: Chống oxy hóa cao, giúp tập trung thư giãn tinh thần. Cách dùng: Đánh tan 2g bột với 60ml nước ấm 75°C. Bảo quản: Ngăn mát tủ lạnh sau khi mở hộp.','images/products/p10.jpg'),
  (2,7,N'Trà Ô Long',N'Hộp 100g',40,180000,N'Công dụng: Thanh nhiệt, hỗ trợ tiêu hóa sau bữa ăn. Cách dùng: Hãm 5g trà với 200ml nước sôi 90°C trong 3 phút. Bảo quản: Nơi khô ráo, tránh mùi lạ.','images/products/p11.jpg'),
  (2,1,N'Trà Gừng Hòa Tan',N'Hộp 20 gói',90,65000,N'Công dụng: Làm ấm cơ thể, giảm cảm lạnh và đầy hơi. Cách dùng: Hòa 1 gói với 120ml nước nóng. Bảo quản: Nơi khô ráo, thoáng mát.','images/products/p12.jpg'),
  (2,5,N'Cà phê Robusta Rang Xay',N'Túi 500g',55,150000,N'Công dụng: Đậm đà, hàm lượng caffeine cao giúp tỉnh táo tức thì. Cách dùng: Pha phin truyền thống, ngon hơn khi dùng với sữa đặc. Bảo quản: Nơi khô thoáng.','images/products/p13.jpg'),
  (2,8,N'Apple Juice',N'Chai 1 lít',70,52000,N'Công dụng: Bổ sung vitamin tự nhiên và giải khát thanh mát. Cách dùng: Lắc đều trước khi uống, ngon hơn khi ướp lạnh. Bảo quản: Giữ lạnh sau khi mở nắp.','images/products/p14.jpg'),
  (2,8,N'Walnut Milk',N'Hộp 900ml',35,78000,N'Công dụng: Bổ sung Omega-3 thực vật tốt cho trí não và tim mạch. Cách dùng: Uống trực tiếp vào bữa sáng hoặc bữa phụ. Bảo quản: Ngăn mát tủ lạnh sau khi mở.','images/products/p15.jpg'),
  (2,7,N'Trà Hoa Cúc Khô',N'Hộp 50g',8,85000,N'Công dụng: Thanh nhiệt, dịu mắt và hỗ trợ ngủ ngon giấc. Cách dùng: Hãm 5-7 bông với 250ml nước nóng, thêm mật ong nếu thích. Bảo quản: Đậy kín nắp, tránh ẩm.','images/products/p16.jpg'),
  (3,9,N'Viên Uống Vitamin C 500mg',N'Hộp 60 viên',50,185000,N'Công dụng: Tăng cường hệ miễn dịch và hỗ trợ sáng da. Cách dùng: Uống 1 viên mỗi ngày sau bữa ăn sáng. Bảo quản: Nơi khô mát dưới 30°C.','images/products/p17.jpg'),
  (3,9,N'Dầu Cá Omega-3',N'Hộp 90 viên',25,320000,N'Công dụng: Hỗ trợ sức khỏe tim mạch, thị lực và não bộ. Cách dùng: Uống 1-2 viên/ngày trong bữa ăn. Bảo quản: Tránh ánh nắng trực tiếp.','images/products/p18.jpg'),
  (3,10,N'Khẩu Trang Y Tế 4 Lớp',N'Hộp 50 cái',200,45000,N'Công dụng: Lọc bụi mịn và ngăn giọt bắn đường hô hấp. Cách dùng: Đeo che kín mũi và cằm, chỉ dùng 1 lần. Bảo quản: Nơi khô ráo, sạch sẽ.','images/products/p19.jpg'),
  (3,10,N'Nhiệt Kế Điện Tử',N'Cái',30,120000,N'Công dụng: Đo thân nhiệt nhanh chóng, chính xác trong 10 giây. Cách dùng: Bấm nút nguồn, đặt đầu đo dưới nách hoặc lưỡi đến khi có tiếng bíp. Bảo quản: Trong hộp nhựa đi kèm.','images/products/p20.jpg'),
  (3,10,N'Dung Dịch Rửa Tay Khô',N'Chai 250ml',90,55000,N'Công dụng: Sát khuẩn nhanh tay mà không gây khô da. Cách dùng: Xịt lượng vừa đủ, xoa đều hai bàn tay trong 20 giây. Bảo quản: Tránh xa nguồn nhiệt và lửa.','images/products/p21.jpg'),
  (3,10,N'Băng Cá Nhân Vải',N'Hộp 100 miếng',150,28000,N'Công dụng: Bảo vệ vết trầy xước nhỏ khỏi bụi bẩn và vi khuẩn. Cách dùng: Vệ sinh vết thương và dán băng cố định, thay mỗi ngày. Bảo quản: Nơi khô thoáng.','images/products/p22.jpg'),
  (3,9,N'Viên Uống Kẽm',N'Hộp 60 viên',3,150000,N'Công dụng: Hỗ trợ đề kháng, giảm rụng tóc và cải thiện vị giác. Cách dùng: Uống 1 viên/ngày sau ăn trưa. Bảo quản: Đậy kín lọ sau khi lấy viên.','images/products/p23.jpg'),
  (3,10,N'Khăn Giấy Ướt Kháng Khuẩn',N'Gói 80 tờ',110,35000,N'Công dụng: Làm sạch tay và bề mặt vật dụng tiện lợi khi di chuyển. Cách dùng: Rút từng tờ và dán kín nắp decal sau khi dùng. Bảo quản: Tránh nơi nhiệt độ cao.','images/products/p24.jpg'),
  (4,13,N'Bình Giữ Nhiệt Inox 500ml',N'Cái',40,245000,N'Công dụng: Giữ nóng 12 giờ và giữ lạnh 24 giờ với lõi inox 316. Cách dùng: Rửa sạch bằng nước ấm trước lần đầu sử dụng. Bảo quản: Mở nắp để khô ráo khi không dùng.','images/products/p25.jpg'),
  (4,12,N'Glass Food Storage Set',N'Bộ 3 hộp',55,135000,N'Công dụng: Bảo quản thực phẩm tươi ngon, dùng được trong lò vi sóng (mở nắp). Cách dùng: Đậy nắp ron silicon kín khí khi trữ tủ lạnh. Bảo quản: Tránh va đập mạnh.','images/products/p26.jpg'),
  (4,12,N'Bộ Dao Bếp 3 Món',N'Bộ 3 món',22,290000,N'Công dụng: Cắt thái thịt, rau củ và gọt trái cây sắc bén. Cách dùng: Rửa sạch và lau khô ngay sau khi chế biến. Bảo quản: Cắm trên giá dao khô ráo.','images/products/p27.jpg'),
  (4,12,N'Thớt Gỗ Tre',N'Cái',48,85000,N'Công dụng: Bề mặt tre ép kháng khuẩn tự nhiên, hạn chế mùn cưa. Cách dùng: Dùng riêng cho thực phẩm chín hoặc rau củ. Bảo quản: Dựng đứng nơi thoáng gió.','images/products/p28.jpg'),
  (4,11,N'Nước Rửa Chén Hương Chanh',N'Chai 750ml',100,48000,N'Công dụng: Đánh bay dầu mỡ nhanh, dịu nhẹ với da tay. Cách dùng: Pha loãng với nước hoặc cho trực tiếp lên miếng rửa chén. Bảo quản: Nơi khô ráo, tránh nắng.','images/products/p29.jpg'),
  (4,11,N'Khăn Lau Đa Năng',N'Gói 5 cái',130,39000,N'Công dụng: Thấm hút nước gấp 5 lần, không để lại xơ vải trên kính/bếp. Cách dùng: Giặt sạch sau mỗi lần lau dầu mỡ. Bảo quản: Phơi khô tự nhiên.','images/products/p30.jpg'),
  (4,13,N'Bình Đun Siêu Tốc 1.7L',N'Cái',15,420000,N'Công dụng: Đun sôi nước nhanh trong 4 phút, tự ngắt khi cạn nước. Cách dùng: Đổ nước giữa vạch Min và Max trước khi bật công tắc. Bảo quản: Lau khô đế tiếp điện.','images/products/p31.jpg'),
  (4,11,N'Túi Rác Cuộn 30 Túi',N'Cuộn 30 túi',6,42000,N'Công dụng: Phân loại rác thải sinh hoạt gọn gàng, dai bền khó rách. Cách dùng: Xé theo đường răng cưa và lồng vào thùng rác. Bảo quản: Nơi khô mát.','images/products/p32.jpg');
GO

-- 4b. ProductPromotion (8 đợt khuyến mãi mẫu - đã chuyển từ Products sang bảng lịch sử 1-N)
INSERT INTO ProductPromotion (ProductID, PromoType, DiscountPercent, PromoStart, PromoEnd, IsActive) VALUES
  (2,  'DISCOUNT', 15,   '2026-11-20', '2026-12-31', 1), -- Wildflower Honey (Active)
  (3,  'DISCOUNT', 8,    '2026-10-01', '2026-10-15', 1), -- ST25 Rice (Ended - already expired)
  (11, 'DISCOUNT', 10,   '2026-11-20', '2026-12-31', 1), -- Trà Ô Long (Active)
  (16, 'DISCOUNT', 20,   '2026-11-25', '2026-12-31', 1), -- Trà Hoa Cúc Khô (Active)
  (21, 'BUY1GET1', NULL, '2026-11-20', '2026-12-31', 1), -- Dung Dịch Rửa Tay Khô (Active)
  (26, 'DISCOUNT', 12,   '2026-11-20', '2026-12-31', 1), -- Bộ Hộp Thủy Tinh (Active)
  (29, 'BUY1GET1', NULL, '2026-11-24', '2026-12-31', 1), -- Nước Rửa Chén Hương Chanh (Active)
  (31, 'DISCOUNT', 10,   '2026-11-27', '2026-12-31', 1); -- Bình Đun Siêu Tốc 1.7L (Active)
GO

-- 5. Voucher & VoucherProduct
INSERT INTO Voucher (Code, Description, DiscountType, DiscountValue, MinOrderAmount, MaxDiscountAmount, StartDate, EndDate, UsageLimit, UsagePerCustomer, UsedCount, IsActive) VALUES
  ('WELCOME10',  N'Giảm 10% cho đơn từ 200.000đ (tối đa 50.000đ)',         'PERCENT', 10,    200000, 50000, '2026-11-01', '2026-12-31', 100,  1,    1, 1),
  ('GIAM30K',    N'Giảm 30.000đ cho đơn từ 300.000đ',                      'AMOUNT',  30000, 300000, NULL,  '2026-11-10', '2026-12-31', NULL, NULL, 1, 1),
  ('THANGMUOI5', N'Giảm 5% (đã hết hạn để thử báo lỗi)',                   'PERCENT', 5,     0,      NULL,  '2026-10-01', '2026-10-31', 50,   1,    0, 1),
  ('HETLUOT',    N'Voucher đã hết lượt dùng (để thử báo lỗi)',             'PERCENT', 8,     0,      NULL,  '2026-11-01', '2026-12-31', 5,    1,    5, 1),
  ('TRACAFE15',  N'Giảm 15% riêng cho nhóm Trà & Cà phê (tối đa 40.000đ)', 'PERCENT', 15,    150000, 40000, '2026-11-01', '2026-12-31', 50,   2,    1, 1);
GO

INSERT INTO VoucherProduct (VoucherID, ProductID) VALUES
  (5, 9), (5, 10), (5, 11), (5, 12), (5, 13);
GO

-- 6. Orders & OrderDetail
INSERT INTO Orders (
    UserID, VoucherID, DateOfPurchase, Amount, Status, PaymentMethod, PaymentStatus, RefundedAt,
    ShippingMethod, ShippingFee, ShippingAddress, ReceiverPhone, VoucherDiscount,
    RejectReason, CancelReason, CreditCardNumber, CreditCardExpiry, BillDate
) VALUES
  (5, NULL, '2026-09-04 18:14:00', 880000, 'COMPLETED', 'CARD', 'PAID', NULL,
   'FAST', 20000, N'23 Võ Văn Tần, Quận 3, TP. Hồ Chí Minh', '0901000004', 0,
   NULL, NULL, '**** **** **** 1234', '06/28', '2026-09-04 18:14:00'),

  (2, NULL, '2026-09-11 10:18:00', 1280000, 'DELIVERED', 'CASH', 'PAID', NULL,
   'FAST', 20000, N'12 Lê Lợi, Quận Ninh Kiều, TP. Cần Thơ', '0901000001', 0,
   NULL, NULL, NULL, NULL, '2026-09-11 10:18:00'),

  (6, NULL, '2026-09-13 16:00:00', 1063000, 'DELIVERED', 'QR', 'PAID', NULL,
   'STANDARD', 12000, N'90 Đường 30/4, Quận Ninh Kiều, TP. Cần Thơ', '0901000005', 0,
   NULL, NULL, NULL, NULL, '2026-09-13 16:00:00'),

  (2, NULL, '2026-09-17 09:45:00', 727000, 'CANCELLED', 'CARD', 'REFUNDED', '2026-09-18 09:45:00',
   'STANDARD', 12000, N'12 Lê Lợi, Quận Ninh Kiều, TP. Cần Thơ', '0901000001', 0,
   NULL, N'Đặt nhầm sản phẩm', '**** **** **** 4242', '12/28', '2026-09-17 09:45:00'),

  (3, NULL, '2026-10-18 14:29:00', 147000, 'REJECTED', 'QR', 'REFUND_PENDING', NULL,
   'STANDARD', 12000, N'45 Hai Bà Trưng, Quận 3, TP. Hồ Chí Minh', '0901000002', 0,
   N'Địa chỉ giao hàng chưa đủ thông tin', NULL, NULL, NULL, '2026-10-18 14:29:00'),

  (6, 1, '2026-11-02 18:28:00', 1239000, 'DELIVERED', 'CARD', 'PAID', NULL,
   'EXPRESS', 35000, N'90 Đường 30/4, Quận Ninh Kiều, TP. Cần Thơ', '0901000005', 50000,
   NULL, NULL, '**** **** **** 9876', '01/30', '2026-11-02 18:28:00'),

  (5, NULL, '2026-11-19 15:30:00', 155000, 'CANCEL_REQUESTED', 'CARD', 'PAID', NULL,
   'FAST', 20000, N'23 Võ Văn Tần, Quận 3, TP. Hồ Chí Minh', '0901000004', 0,
   NULL, N'Đổi ý, muốn gộp chung đơn khác', '**** **** **** 1234', '06/28', '2026-11-19 15:30:00'),

  (4, 5, '2026-11-22 20:45:00', 450000, 'PREPARING', 'CARD', 'PAID', NULL,
   'EXPRESS', 35000, N'78 Nguyễn Trãi, Quận 5, TP. Hồ Chí Minh', '0901000003', 40000,
   NULL, NULL, '**** **** **** 0005', '03/29', '2026-11-22 20:45:00'),

  (6, 2, '2026-12-10 16:43:00', 313000, 'PENDING', 'QR', 'UNPAID', NULL,
   'FAST', 20000, N'90 Đường 30/4, Quận Ninh Kiều, TP. Cần Thơ', '0901000005', 30000,
   NULL, NULL, NULL, NULL, '2026-12-10 16:43:00'),

  (2, NULL, '2026-12-14 16:43:00', 665000, 'PENDING', 'QR', 'UNPAID', NULL,
   'FAST', 20000, N'12 Lê Lợi, Quận Ninh Kiều, TP. Cần Thơ', '0901000001', 0,
   NULL, NULL, NULL, NULL, '2026-12-14 16:43:00');
GO

INSERT INTO OrderDetail (OrderID, ProductID, Quantity, FreeQty, UnitPrice) VALUES
  (1, 31, 1, 0, 420000), (1, 26, 2, 0, 135000), (1, 28, 2, 0, 85000),
  (2, 10, 3, 0, 420000),
  (3, 32, 3, 0, 42000),  (3, 24, 2, 0, 35000),  (3, 13, 2, 0, 150000), (3, 17, 3, 0, 185000),
  (4, 6,  3, 0, 38000),  (4, 13, 1, 0, 150000), (4, 16, 3, 0, 85000),  (4, 8,  2, 0, 98000),
  (5, 26, 1, 0, 135000),
  (6, 8,  3, 0, 98000),  (6, 18, 3, 0, 320000),
  (7, 19, 3, 0, 45000),
  (8, 9,  1, 0, 215000), (8, 12, 2, 0, 65000),  (8, 21, 2, 2, 55000), -- SP 21 đang BUY1GET1 nên FreeQty = 2
  (9, 13, 1, 0, 150000), (9, 4,  3, 0, 25000),  (9, 8,  1, 0, 98000),
  (10, 9, 3, 0, 215000);
GO

-- 7. ReplyTemplate & Review
INSERT INTO ReplyTemplate (CreatedBy, Title, Content, CreatedAt) VALUES
  (1, N'Cảm ơn đánh giá', N'Cảm ơn bạn đã ủng hộ MộcMart. Rất mong được phục vụ bạn ở những lần mua sắm tiếp theo.', '2026-10-20 09:00:00'),
  (1, N'Xin lỗi về trải nghiệm', N'MộcMart xin lỗi vì trải nghiệm chưa tốt. Bạn vui lòng liên hệ hotline cửa hàng để được hỗ trợ ngay nhé.', '2026-10-20 09:00:00'),
  (1, N'Ghi nhận góp ý', N'Cảm ơn góp ý chân thành của bạn, MộcMart sẽ cải thiện chất lượng dịch vụ tốt hơn.', '2026-10-20 09:00:00');
GO

INSERT INTO Review (
    OrderID, ProductID, UserID, ModeratedBy, RepliedBy, TemplateID,
    Rating, Comment, QuickTags, Status, CreatedAt, ModeratedAt, ModerationReason, ReplyContent, RepliedAt
) VALUES
  (1, 28, 5, 8, 1, 1, 4, N'Thớt gỗ tre dùng ổn, bề mặt mịn, giá hợp lý.', N'Chất lượng tốt,Đóng gói kỹ',
   'APPROVED', '2026-09-07 18:14:00', '2026-09-08 00:14:00', NULL,
   N'Cảm ơn bạn đã ủng hộ MộcMart. Rất mong được phục vụ bạn ở những lần mua sắm tiếp theo.', '2026-09-08 03:14:00'),

  (2, 10, 2, 1, 7, 1, 5, N'Matcha thơm đậm vị trà Nhật, pha latte rất ngon.', N'Đúng mô tả,Giao nhanh',
   'APPROVED', '2026-09-14 10:18:00', '2026-09-15 03:18:00', NULL,
   N'Cảm ơn bạn đã ủng hộ MộcMart. Rất mong được phục vụ bạn ở những lần mua sắm tiếp theo.', '2026-09-15 06:18:00'),

  (3, 13, 6, 9, NULL, NULL, 4, N'Cà phê rang mộc thơm, giao hàng nhanh.', N'Giao nhanh,Giá tốt',
   'APPROVED', '2026-09-16 14:32:00', '2026-09-16 18:00:00', NULL, NULL, NULL),

  (6, 8, 6, NULL, NULL, NULL, 5, N'Granola giòn, nhiều hạt dinh dưỡng, rất đáng tiền.', N'Chất lượng tốt,Giá tốt',
   'PENDING', '2026-11-05 18:28:00', NULL, NULL, NULL, NULL);
GO

-- 8. Shift, ShiftRegistration, LoginLog, StaffActionLog, Salary
INSERT INTO Shift (ShiftName, StartTime, EndTime, IsActive) VALUES
  (N'Ca sáng', '08:00:00', '14:00:00', 1),
  (N'Ca tối',  '14:00:00', '22:00:00', 1);
GO

INSERT INTO ShiftRegistration (UserID, ShiftID, ReviewedBy, WorkDate, Status, RegisteredAt, ReviewedAt) VALUES
  (7, 1, 1, '2026-12-14', 'APPROVED', '2026-12-10 09:00:00', '2026-12-10 09:00:00'),
  (8, 2, 1, '2026-12-14', 'APPROVED', '2026-12-10 09:00:00', '2026-12-10 09:00:00'),
  (9, 1, 1, '2026-12-15', 'APPROVED', '2026-12-10 09:00:00', '2026-12-10 09:00:00'),
  (7, 1, 1, '2026-12-15', 'APPROVED', '2026-12-10 09:00:00', '2026-12-10 09:00:00'),
  (8, 2, 1, '2026-12-15', 'APPROVED', '2026-12-10 09:00:00', '2026-12-10 09:00:00');
GO

INSERT INTO LoginLog (UserID, LoginTime, LogoutTime, IPAddress, IsOvertime) VALUES
  (7, '2026-12-14 08:00:00', '2026-12-14 14:00:00', '192.168.1.10', 0),
  (8, '2026-12-14 14:00:00', '2026-12-14 22:15:00', '192.168.1.11', 1);
GO

INSERT INTO StaffActionLog (UserID, ActionType, TargetTable, TargetID, Detail, CreatedAt) VALUES
  (8, 'CONFIRM_ORDER',   'Orders', 8, N'Xác nhận đơn hàng, chuyển sang đang chuẩn bị', '2026-11-22 20:50:00'),
  (7, 'REJECT_ORDER',    'Orders', 5, N'Từ chối đơn: Địa chỉ giao hàng chưa đủ thông tin', '2026-10-18 15:00:00'),
  (8, 'MODERATE_REVIEW', 'Review', 1, N'Duyệt hiển thị đánh giá sản phẩm', '2026-09-08 00:14:00');
GO

INSERT INTO Salary (UserID, ApprovedBy, PayYear, PayMonth, TotalHours, OvertimeCount, HourlyRate, Bonus, Deduction, BaseAmount, NetAmount, Note, Status, CreatedAt, ApprovedAt, PaidAt, PaymentMethod) VALUES
  (7, 1, 2026, 11, 96.00, 0, 28000, 0, 0,     2688000, 2688000, N'Lương tháng 11/2026 đã chốt', 'PAID',     '2026-12-01 08:00:00', '2026-12-01 09:00:00', '2026-12-02 10:00:00', 'BANK'),
  (8, 1, 2026, 11, 96.00, 1, 30000, 0, 20000, 2880000, 2860000, N'Trừ 1 lần quá giờ (20.000đ)', 'PAID',     '2026-12-01 08:00:00', '2026-12-01 09:00:00', '2026-12-02 10:00:00', 'BANK'),
  (9, 1, 2026, 11, 90.00, 0, 27000, 0, 0,     2430000, 2430000, N'Lương tháng 11/2026 đã duyệt', 'APPROVED', '2026-12-01 08:00:00', '2026-12-01 09:00:00', NULL, NULL);
GO

-- 9. Wishlist, ChatSession, ChatMessage, Banner, News, NewsProduct
INSERT INTO Wishlist (UserID, ProductID, CreatedAt) VALUES
  (2, 9,  '2026-11-10 10:00:00'),
  (2, 18, '2026-11-10 15:00:00'),
  (3, 2,  '2026-11-11 01:00:00'),
  (6, 10, '2026-11-12 07:00:00');
GO

INSERT INTO ChatSession (UserID, StartedAt, EndedAt, Status) VALUES
  (2,    '2026-11-26 10:00:00', '2026-11-26 10:06:00', 'CLOSED'),
  (NULL, '2026-11-28 14:30:00', '2026-11-28 14:33:00', 'CLOSED');
GO

INSERT INTO ChatMessage (SessionID, Sender, MessageContent, SentAt) VALUES
  (1, 'CUSTOMER', N'Cho mình hỏi MộcMart có những hình thức giao hàng nào?', '2026-11-26 10:00:10'),
  (1, 'BOT',      N'MộcMart có 3 hình thức giao hàng: Same-Day Express (35.000đ), Fast Delivery (20.000đ) và Standard (12.000đ).', '2026-11-26 10:00:14'),
  (2, 'GUEST',    N'Thanh toán bằng QR như thế nào?', '2026-11-28 14:30:12'),
  (2, 'BOT',      N'Bạn chọn QR chuyển khoản ở bước thanh toán, quét mã QR động và bấm "Tôi đã chuyển khoản".', '2026-11-28 14:30:16');
GO

INSERT INTO Banner (CreatedBy, Title, ImageURL, LinkURL, DisplayOrder, StartDate, EndDate, IsActive) VALUES
  (1, N'Ưu đãi tháng 12 - Nông sản sạch Cần Thơ', 'images/banners/b01.jpg', 'shop.xhtml?promo=1', 1, '2026-12-01', '2026-12-31', 1),
  (1, N'Sản phẩm mới lên kệ', 'images/banners/b02.jpg', 'shop.xhtml?sort=newest', 2, NULL, NULL, 1),
  (1, N'Góc sống khỏe cùng MộcMart', 'images/banners/b03.jpg', 'news.xhtml', 3, NULL, NULL, 1);
GO

INSERT INTO News (CreatedBy, Title, Summary, Content, ThumbnailURL, Status, ViewCount, CreatedAt, PublishedAt) VALUES
  (1, N'MộcMart khai trương cửa hàng tại Cần Thơ & ra mắt website',
   N'Trải nghiệm mua sắm nông sản sạch trực tiếp tại Số 1 Lý Tự Trọng, Ninh Kiều, Cần Thơ và đặt hàng trực tuyến.',
   N'MộcMart chính thức phục vụ khách hàng tại Số 1 Lý Tự Trọng, Ninh Kiều, Cần Thơ cùng hệ thống đặt hàng trực tuyến tiện lợi với 4 nhóm hàng thiết yếu.',
   '/resources/images/news/n01.jpg', 'PUBLISHED', 128, '2026-11-20 09:00:00', '2026-11-20 09:30:00'),

  (1, N'Gợi ý quà tặng cuối năm từ trà và cà phê rang mộc',
   N'Những lựa chọn quà tặng tinh tế từ trà Matcha Uji, trà Ô Long và cà phê Arabica Cầu Đất.',
   N'Cuối năm là dịp tri ân người thân và đối tác. MộcMart gợi ý bộ sản phẩm trà và cà phê nguyên bản được nhiều khách hàng yêu thích nhất.',
   '/resources/images/news/n02.jpg', 'PUBLISHED', 86, '2026-11-28 14:00:00', '2026-11-28 14:20:00');
GO

INSERT INTO NewsProduct (NewsID, ProductID) VALUES
  (2, 9), (2, 10), (2, 11);
GO


-- DỮ LIỆU BỔ SUNG (Của VY 28/12/2026)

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


SET QUOTED_IDENTIFIER ON;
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
