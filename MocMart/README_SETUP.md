# MocMart — Online Supermarket System (Jakarta EE 11 / EJB / JSF / GlassFish 8)

## 1. Yeu cau moi truong
- JDK 17+
- NetBeans 20+
- GlassFish Server 8 (Jakarta EE 11) + Microsoft SQL Server JDBC Driver (`mssql-jdbc` copy vao `glassfish/domains/domain1/lib/`)
- SQL Server 2019/2022

## 2. Cai dat Database
1. Mo SQL Server Management Studio (SSMS) va chay file `database/MocMartDB_v13-v3.sql`.
2. De nap them 4 banner va 2 bai viet mau, chay tiep `database/MocMartDB_extra_data.sql` (chi chay mot lan cho moi database).
   Neu database da co du lieu, khong chay lai file v13-v3 vi script nay tao lai database; chi chay `MocMartDB_extra_data.sql` mot lan.
3. De them 3 banner va 3 bai viet tu hinh anh campaign, chay `database/MocMartDB_campaign_news.sql`. Script co the chay lai ma khong tao ban ghi trung; cac bai viet duoc lien ket voi san pham theo ten trong catalog.
4. Kiem tra tai khoan SQL `sa / sa` (hoac sua trong `MocMart-ejb/src/conf/META-INF/glassfish-resources.xml`).
5. Tai khoan demo:
   - Admin: `admin` / `admin@123`
   - Customer: `an` / `Cust@123` (hoac `bich`, `cuong`, `dung`, `ha`)
   - Staff: `staff1` / `Staff@123` (chi dang nhap duoc trong gio ca duoc giao trong bang `ShiftRegistration`)

## 3. Cau hinh Local AI Auto-Fill
1. Cai Ollama for Windows va mo ung dung Ollama.
2. Mo PowerShell va tai model vision: `ollama pull gemma3:4b` (can vai GB dung luong dia).
3. Ung dung mac dinh goi Ollama tai `http://127.0.0.1:11434`; model va timeout co the chinh trong `MocMart-ejb/src/java/META-INF/ai-config.properties`.

4. Vao `Admin -> Products -> Add Product` hoac `Edit Product` de dung **AI Auto-Fill** voi ten, quy cach hoac anh san pham. AI chay tren may local, khong can API key hay billing.
5. Tinh nang **AI Draft** trong `Admin -> Product News` cung dung Ollama: chon toi da 5 san pham, tao ban nhap tin, sau do admin xem lai va tu publish. Timeout mac dinh la 180 giay.


## 4. Mo va chay tren NetBeans
1. Open Project -> chon thu muc `MocMart` (co icon EAR).
2. Clean and Build -> Run (truy cap `http://localhost:8080/MocMart/`).
