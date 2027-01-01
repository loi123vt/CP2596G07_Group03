import os
import re
import copy
import zipfile
import xml.etree.ElementTree as ET
from xml.sax.saxutils import escape


SOURCE = r"C:\Users\PC\Downloads\CP2496G07_Group06_Symphony_IT_Courses_updated.docx"
FORM6 = r"C:\Users\PC\Downloads\MocMart_Form6_Database_Design.docx"
OUTPUT = r"C:\Users\PC\Downloads\MocMart\CP2596G07_Group03_MocMart_Final_Report.docx"
USECASE = r"C:\Users\PC\Downloads\SEM4_Moc_Mart-Supermarket sys.jpg"
ERD = r"C:\Users\PC\Downloads\MocMart_ER_v13-MocMart ER v13.drawio.png"
W = "http://schemas.openxmlformats.org/wordprocessingml/2006/main"
R = "http://schemas.openxmlformats.org/officeDocument/2006/relationships"
PKG_REL = "http://schemas.openxmlformats.org/package/2006/relationships"
CT = "http://schemas.openxmlformats.org/package/2006/content-types"


def esc(value):
    return escape(str(value), {'"': "&quot;"})


def run(value, bold=False, size=22, color=None, italic=False):
    props = [f'<w:sz w:val="{size}"/>', f'<w:szCs w:val="{size}"/>',
             '<w:rFonts w:ascii="Times New Roman" w:hAnsi="Times New Roman"/>']
    if bold:
        props.append("<w:b/>")
    if italic:
        props.append("<w:i/>")
    if color:
        props.append(f'<w:color w:val="{color}"/>')
    return '<w:r><w:rPr>' + "".join(props) + '</w:rPr><w:t xml:space="preserve">' + esc(value) + "</w:t></w:r>"


def para(text="", level=0, align=None, keep=False, italic=False):
    if level == 1:
        size, color, after = 32, "1F4E78", 180
    elif level == 2:
        size, color, after = 26, "2F75B5", 120
    elif level == 3:
        size, color, after = 23, "404040", 80
    else:
        size, color, after = 22, None, 120
    props = [f'<w:spacing w:after="{after}" w:line="300" w:lineRule="auto"/>']
    if align:
        props.append(f'<w:jc w:val="{align}"/>')
    if keep:
        props.append("<w:keepNext/>")
    content = []
    for index, line in enumerate(str(text).split("\n")):
        if index:
            content.append('<w:r><w:br/></w:r>')
        if line:
            content.append(run(line, bold=(level > 0), size=size, color=color, italic=italic))
    if not content:
        content.append(run("", size=size))
    return "<w:p><w:pPr>" + "".join(props) + "</w:pPr>" + "".join(content) + "</w:p>"


def table(headers, rows, widths=None):
    count, total = len(headers), 9360
    if widths is None:
        widths = [total // count] * count
        widths[-1] += total - sum(widths)
    borders = (
        '<w:tblBorders><w:top w:val="single" w:sz="5" w:color="B4C7E7"/>'
        '<w:left w:val="single" w:sz="5" w:color="B4C7E7"/>'
        '<w:bottom w:val="single" w:sz="5" w:color="B4C7E7"/>'
        '<w:right w:val="single" w:sz="5" w:color="B4C7E7"/>'
        '<w:insideH w:val="single" w:sz="4" w:color="D9E2F3"/>'
        '<w:insideV w:val="single" w:sz="4" w:color="D9E2F3"/></w:tblBorders>'
    )

    def make_cell(value, header, width):
        tcpr = f'<w:tcW w:w="{width}" w:type="dxa"/>'
        if header:
            tcpr += '<w:shd w:fill="1F4E78"/><w:vAlign w:val="center"/>'
        rpr = '<w:rPr><w:sz w:val="18"/><w:szCs w:val="18"/><w:rFonts w:ascii="Times New Roman" w:hAnsi="Times New Roman"/>'
        if header:
            rpr += "<w:b/><w:color w:val=\"FFFFFF\"/>"
        rpr += "</w:rPr>"
        runs = []
        for index, line in enumerate(str(value).split("\n")):
            if index:
                runs.append('<w:r><w:br/></w:r>')
            if line:
                runs.append(rpr.replace("<w:rPr>", "<w:rPr>", 1) + "") if False else None
                runs.append("<w:r>" + rpr + '<w:t xml:space="preserve">' + esc(line) + "</w:t></w:r>")
        if not runs:
            runs.append("<w:r>" + rpr + "<w:t></w:t></w:r>")
        return '<w:tc><w:tcPr>' + tcpr + '</w:tcPr><w:p><w:pPr><w:spacing w:after="50" w:line="240" w:lineRule="auto"/></w:pPr>' + "".join(runs) + "</w:p></w:tc>"

    out = ['<w:tbl><w:tblPr><w:tblW w:w="9360" w:type="dxa"/><w:tblLayout w:type="fixed"/>' + borders + "</w:tblPr><w:tblGrid>"]
    out.extend(f'<w:gridCol w:w="{width}"/>' for width in widths)
    out.append("</w:tblGrid><w:tr><w:trPr><w:tblHeader/></w:trPr>")
    out.extend(make_cell(value, True, widths[i]) for i, value in enumerate(headers))
    out.append("</w:tr>")
    for row in rows:
        values = list(row) + [""] * max(0, count - len(row))
        out.append("<w:tr>")
        out.extend(make_cell(values[i], False, widths[i]) for i in range(count))
        out.append("</w:tr>")
    out.append("</w:tbl>")
    return "".join(out)


def jpeg_size(data):
    i = 2
    while i < len(data):
        if data[i] != 0xFF:
            i += 1
            continue
        while i < len(data) and data[i] == 0xFF:
            i += 1
        marker = data[i]
        i += 1
        if marker in (0xD8, 0xD9) or 0xD0 <= marker <= 0xD7:
            continue
        length = int.from_bytes(data[i:i + 2], "big")
        if marker in (0xC0, 0xC1, 0xC2, 0xC3, 0xC5, 0xC6, 0xC7, 0xC9, 0xCA, 0xCB, 0xCD, 0xCE, 0xCF):
            return int.from_bytes(data[i + 5:i + 7], "big"), int.from_bytes(data[i + 3:i + 5], "big")
        i += length
    raise ValueError("Could not read JPEG dimensions")


def image_xml(rel_id, name, data, ext, width_inches, doc_id):
    if ext == "png":
        width, height = int.from_bytes(data[16:20], "big"), int.from_bytes(data[20:24], "big")
    else:
        width, height = jpeg_size(data)
    cx = int(width_inches * 914400)
    cy = int(cx * height / width)
    return (
        '<w:p><w:pPr><w:jc w:val="center"/><w:spacing w:after="100"/></w:pPr><w:r><w:drawing>'
        f'<wp:inline distT="0" distB="0" distL="0" distR="0"><wp:extent cx="{cx}" cy="{cy}"/>'
        f'<wp:effectExtent l="0" t="0" r="0" b="0"/><wp:docPr id="{doc_id}" name="{esc(name)}"/>'
        '<wp:cNvGraphicFramePr><a:graphicFrameLocks noChangeAspect="1"/></wp:cNvGraphicFramePr>'
        '<a:graphic><a:graphicData uri="http://schemas.openxmlformats.org/drawingml/2006/picture">'
        f'<pic:pic><pic:nvPicPr><pic:cNvPr id="{doc_id}" name="{esc(name)}"/>'
        '<pic:cNvPicPr><a:picLocks noChangeAspect="1"/></pic:cNvPicPr></pic:nvPicPr>'
        f'<pic:blipFill><a:blip r:embed="{rel_id}"/><a:stretch><a:fillRect/></a:stretch></pic:blipFill>'
        f'<pic:spPr><a:xfrm><a:off x="0" y="0"/><a:ext cx="{cx}" cy="{cy}"/></a:xfrm>'
        '<a:prstGeom prst="rect"><a:avLst/></a:prstGeom></pic:spPr></pic:pic>'
        '</a:graphicData></a:graphic></wp:inline></w:drawing></w:r></w:p>'
    )


blocks = []


def add(text="", level=0, **kwargs):
    blocks.append(para(text, level=level, **kwargs))


def add_table(headers, rows, widths=None):
    blocks.append(table(headers, rows, widths))


def form(title):
    blocks.append('<w:p><w:r><w:br w:type="page"/></w:r></w:p>')
    add(title, level=1, keep=True)


def section(title):
    add(title, level=2, keep=True)


def bullet(text):
    add("- " + text)


form("FORM 2A - CUSTOMER REQUIREMENTS SPECIFICATION (CRS)")
add("Project: Mộc Mart Online Supermarket System")
add("Basis: supplied main use-case diagram, MocMartDB_final.sql, ERD, and current Java/JSF/EJB project source.")
section("1. Project overview")
add("Mộc Mart is an online supermarket system for product discovery, comparison, ordering and store operations. The application separates public storefront pages, customer self-service, staff operations and administrator configuration. The source is a Jakarta EE web application using JSF, EJB/JPA, SQL Server and GlassFish.")
section("2. Scope")
add("Current source includes public catalogue/content, customer accounts, wishlist, cart, checkout, order history, reviews and invoice; staff order/review/shift/payroll views; administrator account, catalogue, voucher, content, order, workforce and dashboard functions; and local Ollama-assisted product data entry.")
bullet("UC06 describes an AI chatbot. ChatSession/ChatMessage tables and an allowlisted staff chat route exist, but no chatbot page/controller/service was found in reviewed source. The interactive chatbot is not evidenced by this code snapshot.")
bullet("Form 1 also mentions AI voucher drafting, flash-sale suggestions and news drafting. The reviewed source evidences product Auto-Fill only; the other AI workflows were not found.")
section("3. Actors and access")
add_table(["Actor", "Responsibilities and access"], [
    ("Guest", "Browse home, about, catalogue, product details and published news; search/filter and compare. Cannot order or save a wishlist until signing in."),
    ("Customer", "Register/sign in; manage profile/password; save wishlist; use cart, voucher and checkout; view orders/invoices; request cancellation/return/refund; confirm receipt; submit eligible reviews."),
    ("Staff", "Sign in only during an assigned active shift; access dashboard, order/review operations, own shift/payroll views and allowlisted endpoints. Chat UI was not found."),
    ("Admin", "Manage users/staff, products, categories, brands, promotions, vouchers, banners, news, orders, shifts, payroll, review replies and reports.")
], [1700, 7660])
section("4. Main use cases and implementation traceability")
add_table(["ID / use case", "Actors", "Code evidence / status"], [
    ("UC01 Manage Account and Access", "Guest, Customer, Staff, Admin", "Implemented: registration, sign-in/out, profile and password flows. Staff sign-in checks an active shift. Forgot-password generates an in-app temporary password; it is not an email workflow."),
    ("UC02 Manage Users", "Admin", "Implemented: search/filter, staff create/edit, lock/unlock, password reset and guarded deletion."),
    ("UC03 Manage Wishlist", "Customer", "Implemented: persisted add/remove/list; inactive products are omitted."),
    ("UC04 Manage Orders", "Customer, Staff, Admin", "Implemented: cart/checkout, order history/invoice, QR notice/verification, fulfillment, cancellation/return/refund and periodic expired-QR maintenance."),
    ("UC05 Manage Ratings and Reviews", "Customer, Staff, Admin", "Implemented: eligible-order reviews, moderation, replies/templates. Current submit code sets new reviews to APPROVED immediately."),
    ("UC06 Chat with AI Chatbot", "Guest, Customer, Staff", "Not evidenced as an interactive feature. Chat persistence entities exist; product AI Auto-Fill is a separate admin feature."),
    ("UC07 View Home Page and About Us", "Guest, Customer", "Implemented: home, about, catalogue, banners, product pages and published news."),
    ("UC08 Manage Products", "Admin", "Implemented: product CRUD, images, visibility, stock, campaigns, low-stock data and local AI Auto-Fill."),
    ("UC09 Manage Categories", "Admin", "Implemented: category management and product association."),
    ("UC10 Manage Brands", "Admin", "Implemented: brand management and product association."),
    ("UC11 Manage Vouchers", "Admin; Customer at checkout", "Implemented: voucher CRUD/activation and checkout validation/calculation, including limits and optional product scope."),
    ("UC12 Manage Banners", "Admin", "Implemented: create/edit, image upload, ordering, activation and storefront display."),
    ("UC13 Manage News", "Admin; Guest, Customer", "Implemented: news CRUD/publish state, product links, listing and detail views."),
    ("UC14 Manage Salary", "Admin, Staff", "Implemented: monthly payroll refresh/approval and staff self-service salary view."),
    ("UC15 Manage Shifts", "Admin, Staff", "Implemented: shift assignment, attendance reporting and staff self-service; active assignment gates Staff sign-in."),
    ("UC16 View Reports and Analytics Dashboard", "Admin, Staff", "Implemented: order/revenue/payroll/stock and category/brand summaries; Excel export endpoint is present.")
])
add("Figure 1. Main use-case diagram supplied by the project team.", italic=True, align="center")
blocks.append("USECASE_IMAGE")
section("5. Business rules and assumptions")
add_table(["Area", "Rule reflected by source/schema"], [
    ("Account", "Usernames and email addresses are unique. Roles are Admin, Staff or Customer. MustChangePassword redirects users to the change-password page."),
    ("Staff access", "Staff sign-in is rejected and logged when no active shift is assigned. Staff routes are allowlisted by AuthFilter."),
    ("Catalogue and stock", "Only active products may be ordered. Product/category/brand are required for save. Negative price/quantity and case-insensitive duplicate names are rejected. Referenced products are hidden rather than deleted."),
    ("Promotions", "Product campaigns support DISCOUNT (1-90%) and BUY1GET1. Active date ranges for one product cannot overlap; Buy 1 Get 1 deducts purchased and free units."),
    ("Cart and totals", "Cart quantity is checked against stock. Shipping fees in code: 12,000 VND STANDARD, 20,000 FAST, 35,000 EXPRESS. Total = merchandise - voucher + shipping, floored at zero."),
    ("Payment", "Payment methods are QR, CARD and CASH. CARD orders are marked paid during order creation; no live payment gateway was found. QR orders require staff verification before preparation."),
    ("Reviews", "A customer may review a product in their own DELIVERED/COMPLETED order once per order/product, with a 1-5 rating. Current submit code sets status APPROVED."),
    ("Order state", "Order transitions are guarded in the EJB layer. Paid non-cash rejected orders may enter refund-pending state; cancellation/return requests are reviewed by staff/admin.")
])
section("6. Non-functional requirements")
bullet("Security: authentication, role checks, session-protected routes, hashed passwords, masked stored card numbers and login/action audit records. Current SHA-256 password hashing should be upgraded to a salted adaptive hash before production.")
bullet("Data integrity: foreign keys, unique/CHECK constraints, transaction-scoped order creation and pessimistic product locks protect key records and stock.")
bullet("Usability: catalogue search/filter, pagination, comparison (up to four), VND formatting, validation feedback and staff/customer self-service.")
bullet("Deployment: requires a configured Jakarta EE server, SQL Server connection and JDBC driver. Product AI Auto-Fill additionally requires local Ollama/model; manual entry remains available.")
bullet("Auditability: login/logout and staff/admin actions are represented by LoginLog and StaffActionLog.")

form("FORM 2B - CUSTOMER ACCEPTANCE CRITERIA")
add("These are testable acceptance conditions derived from current code and schema, not a claim that they have been executed.")
add_table(["ID", "Acceptance condition", "Expected result"], [
    ("AC-01", "Register with unique username/email and valid required fields.", "Account is created; duplicate username/email is rejected."),
    ("AC-02", "Sign in with invalid credentials, locked account, or Staff without active shift.", "Access is denied; failed/out-of-shift Staff sign-in is logged."),
    ("AC-03", "Open protected route without session or as role without permission.", "Request is redirected/denied; Staff can access only allowlisted pages."),
    ("AC-04", "Browse, search, filter, paginate and compare products.", "Active products are shown; comparison is capped at four."),
    ("AC-05", "Add inactive/out-of-stock product or quantity above stock.", "Operation is rejected and inventory is unchanged."),
    ("AC-06", "Checkout with valid Buy 1 Get 1 promotion.", "Purchased and free quantities are recorded and deducted from stock."),
    ("AC-07", "Apply expired/inactive/over-limit/product-ineligible voucher.", "Voucher is rejected and no invalid discount is applied."),
    ("AC-08", "Place order with valid cart and shipping/payment selection.", "Order, details, amount, voucher use and inventory update consistently."),
    ("AC-09", "Move QR order PENDING -> PREPARING without verified payment.", "Transition is rejected; QR verification is required."),
    ("AC-10", "Request cancellation/return for an unowned order or invalid state.", "Request is rejected; valid requests enter staff review."),
    ("AC-11", "Submit review for eligible order/product twice.", "Eligible review is saved once; duplicate is rejected."),
    ("AC-12", "Save product with duplicate name, missing category/brand or negative amount.", "Validation blocks saving."),
    ("AC-13", "Sign in Staff inside and outside assigned shift.", "Outside shift is rejected/logged; active assignment permits sign-in."),
    ("AC-14", "Generate and approve payroll for a selected month.", "Payroll is refreshed from attendance and approval locks it per facade logic."),
    ("AC-15", "Refresh dashboard for selected month.", "Revenue excludes shipping and includes delivered/completed orders; payroll/status/stock summaries display."),
    ("AC-16", "Use Product AI Auto-Fill while Ollama is unavailable.", "Clear service error is returned; manual product entry remains available.")
])

form("FORM 3 - PROJECT PLAN")
add("Work packages are dependency-ordered. The repository identifies Team 03 but provides no reliable individual ownership or dated schedule; none is invented here.")
add_table(["Phase", "Work package", "Deliverable / evidence", "Dependency / status"], [
    ("1 Requirements", "Define actors, scope, business rules and use cases.", "Problem Definition and supplied UC diagram.", "Inputs available; reconcile chatbot/AI scope."),
    ("2 Data design", "Model entities, relationships, constraints and SQL.", "MocMartDB_final.sql and supplied ERD.", "Available; execute against target SQL Server."),
    ("3 Architecture", "Configure web/EJB, persistence, deployment and resources.", "EAR project, JSF, EJB/JPA and GlassFish configuration.", "Present; deployment not run for this report."),
    ("4 Customer storefront", "Account, catalogue, wishlist, cart, checkout and reviews.", "JSF pages, Storefront/Auth/Cart beans.", "Source present; runtime testing needed."),
    ("5 Operations/admin", "Orders, users, catalogue/content, workforce and reports.", "Admin pages, managed beans and facades.", "Source present; see Form 10 tests."),
    ("6 AI helper", "Connect product Auto-Fill to local model and validate suggestions.", "ProductAiBean, LocalAiClientService and servlet.", "Implemented; Ollama/model setup required."),
    ("7 Verification", "Build, deploy, execute acceptance tests and close gaps.", "Logs, test evidence and release checklist.", "Not verified here; chatbot/AI scope open.")
])
section("Milestones and release gates")
add_table(["Gate", "Exit condition"], [
    ("G1 Requirements", "Actors, use cases, implemented scope and exclusions approved."),
    ("G2 Data baseline", "SQL executes on target server and ERD matches deployed schema."),
    ("G3 Feature baseline", "Core storefront, order, admin and staff flows pass tests."),
    ("G4 Deployment", "EAR deploys on GlassFish and database resources resolve."),
    ("G5 Handover", "Test evidence, known gaps, setup guide and checklist are reviewed.")
])

form("FORM 4 - ARCHITECTURE AND GUI STANDARD OF APPLICATION")
section("1. Logical architecture")
add("Browser -> JSF/Facelets views -> CDI/JSF managed beans (mypack.mbeans) -> EJB facades/business services (mypack.sbeans) -> JPA entities (mypack.ebeans) -> SQL Server. Servlets and AuthFilter handle selected HTTP tasks and access control. Product AI requests pass through ProductAiServlet/ProductAiBean to local Ollama, not a hosted AI service.")
add_table(["Layer", "Observed implementation"], [
    ("Presentation", "JSF pages under MocMart/web; storefront and admin templates."),
    ("Web/controller", "Session/view scoped beans for authentication, storefront, cart/checkout, orders, catalogue, reviews, shifts and dashboard."),
    ("Business/data", "EJB facade interfaces/implementations using JPA EntityManager and transactions."),
    ("Persistence", "JPA entities mapped to SQL Server tables; persistence and GlassFish JDBC resources are configured in project files."),
    ("AI integration", "LocalAiClientService sends structured JSON to Ollama; ProductAiBean validates returned category/brand IDs before populating an admin form."),
    ("Scheduled task", "OrderScheduleBean runs maintenance every 15 minutes and logs when expired QR orders are auto-cancelled.")
])
section("2. Security boundary")
add("AuthFilter protects /admin/* and /secure/*, redirects unauthenticated requests, enforces must-change-password routing, blocks Customers from admin pages, and limits Staff to a fixed allowlist. Authentication records login events. Staff login also checks the active assigned shift.")
section("3. GUI conventions observed")
bullet("Separate storefront and administration templates; public pages support discovery and customer self-service.")
bullet("Search/filter/pagination for admin lists and FacesMessage feedback for validation and operations.")
bullet("VND formatting and visible order/product statuses; unavailable products are disabled/hidden.")
bullet("Staff operations are narrower than Admin operations.")
section("4. Technology baseline")
add_table(["Component", "Project setup baseline"], [
    ("Runtime", "JDK 17+, Jakarta EE 11, GlassFish Server 8"),
    ("Web/EJB", "JSF/Facelets, CDI-managed beans, EJB services and JPA"),
    ("Database", "SQL Server 2019/2022 and Microsoft JDBC driver"),
    ("Development", "NetBeans 20+ EAR project"),
    ("Optional AI", "Local Ollama and configured model; setup guide default is gemma3:4b.")
])

form("FORM 5 - INTERFACE DESIGN DOCUMENT")
add("This interface inventory is derived from source XHTML paths; it is not a set of screenshots or a runtime verification claim.")
add_table(["Area / route", "Users", "Main purpose"], [
    ("/index.xhtml; /about.xhtml", "Guest, Customer", "Home, banners, featured/new products and company information."),
    ("/shop.xhtml; /productDetail.xhtml", "Guest, Customer", "Catalogue search/filter/sort, details, ratings, compare up to four and wishlist action."),
    ("/news.xhtml; /newsDetail.xhtml", "Guest, Customer", "Published news search/list, article details and linked products."),
    ("/login.xhtml; /register.xhtml", "Guest", "Authentication and customer registration."),
    ("/secure/cart.xhtml; /secure/checkout.xhtml", "Customer", "Persistent cart, voucher, shipping/payment selection and order submission."),
    ("/secure/orders.xhtml; /secure/invoice.xhtml", "Customer; authorized staff/admin for invoice", "Order history, status/timeline, customer actions and invoice."),
    ("/secure/profile.xhtml; /secure/changePassword.xhtml; /secure/wishlist.xhtml", "Signed-in users as applicable", "Profile/password, forced password change and saved products."),
    ("/admin/dashboard.xhtml", "Admin, Staff", "Monthly summaries, urgent orders and low-stock information."),
    ("/admin/user.xhtml", "Admin", "User search/filter, staff maintenance, lock/reset and safe deletion."),
    ("/admin/product.xhtml; /admin/productForm.xhtml", "Admin", "Catalogue, inventory, images, campaigns and AI Auto-Fill."),
    ("/admin/category.xhtml; /admin/brand.xhtml; /admin/voucher.xhtml", "Admin", "Manage taxonomy and voucher rules."),
    ("/admin/banner.xhtml; /admin/news.xhtml", "Admin", "Manage banners and news/product links."),
    ("/admin/order.xhtml; /admin/orderDetail.xhtml; /admin/review.xhtml", "Admin, Staff", "Order processing and review moderation/replies."),
    ("/admin/shift.xhtml; /admin/salary.xhtml; /admin/myShift.xhtml; /admin/mySalary.xhtml", "Admin, Staff", "Assign shifts, review attendance, payroll and staff self-service.")
])
section("Interface states and feedback")
bullet("Validation feedback covers invalid credentials, unavailable products, stock limits, invalid vouchers and rejected order transitions.")
bullet("A dedicated interactive chatbot screen was not located in the checked source tree; do not present it as a completed interface.")

blocks.append("FORM6_CONTENT")

form("FORM 7 - PROCESS DESIGN DOCUMENT")
section("1. Customer order and payment flow")
add("1) Customer signs in and loads the saved cart. 2) Product data is refreshed and active status/stock checked. 3) Customer selects address, receiver phone, shipping, payment and optional voucher. 4) OrderFacade locks product rows, rechecks inventory/promotion quantities, validates/recalculates voucher, computes total and creates Orders/OrderDetail. 5) Inventory and voucher usage are updated and the persistent cart is cleared.")
add_table(["Current state", "Action / guard", "Next state"], [
    ("PENDING", "Reject with reason, or prepare only after required QR verification.", "REJECTED or PREPARING"),
    ("PREPARING", "Staff/Admin dispatches order.", "SHIPPING"),
    ("SHIPPING", "Staff/Admin records delivery; CASH becomes paid at delivery.", "DELIVERED"),
    ("DELIVERED", "Customer confirms receipt.", "COMPLETED"),
    ("Eligible order", "Customer requests cancellation/return; staff/admin reviews.", "Request/refund states")
])
add("QR transfer notice and staff verification are recorded in StaffActionLog. Order maintenance runs every 15 minutes for expired QR orders; exact expiry timing should be confirmed by acceptance testing.")
section("2. Authentication and attendance")
add("AuthMB verifies the stored password hash and active flag. Staff must have an active assigned shift before a session is created. Login IP/time is recorded. MustChangePassword routes users to forced password change. Logout records logout/overtime state and invalidates the session.")
section("3. Product administration and local AI Auto-Fill")
add("Admin provides a product name and/or image. ProductAiBean supplies current categories, price context and brands to the local model; returned IDs are accepted only if present in the database. Suggestions populate the product form for Admin review. Saving still requires valid name/category/brand, nonnegative amount and valid campaign input. Ollama errors are shown; manual entry remains available.")
section("4. Shift and payroll")
add("Admin assigns Staff to a Shift and WorkDate. LoginLog provides attendance data. Admin selects month/year, refreshes payroll from attendance, reviews totals and approves/locks payroll. Staff can view assigned shifts and salary records.")
section("5. Chatbot workflow status")
add("ChatSession and ChatMessage can persist conversations, but no complete message-processing/UI workflow was found. A controller/service, view, access rules and tests are needed before UC06 can be considered implemented.")

form("FORM 8 - CODING STANDARDS DOCUMENT")
add("This section records conventions visible in source; it does not claim a separate enforced formatter or static-analysis configuration.")
add_table(["Concern", "Observed convention / recommendation"], [
    ("Packages", "Separate web beans, servlets/utilities, EJB facades, entities and DTOs under mypack.mbeans, servlets/utils, sbeans, ebeans and dto."),
    ("Naming", "Java classes use PascalCase; methods/fields use camelCase; entity fields map to SQL Server columns/tables."),
    ("Business logic", "JSF beans handle screen state/feedback; EJB facades/services perform persistence and multi-step business operations."),
    ("Persistence", "JPA EntityManager/typed queries are used. Order placement uses pessimistic locks before stock validation/decrement."),
    ("Validation", "Validate input/business state before persistence; surface errors through FacesMessage or explicit servlet responses."),
    ("Transactions", "Use EJB transactions for order/payroll operations and retain SQL constraints as final integrity guards."),
    ("Security", "Passwords currently use SHA-256. Recommendation: migrate to salted adaptive hashing and protect temporary-password delivery; integrate a real payment provider before production."),
    ("AI calls", "Keep endpoint configurable/local by default; validate structured output against database IDs and retain manual-entry fallback.")
])

form("FORM 9 - TASK SHEET")
add("Task ownership is assigned to Team 03 because the supplied materials do not establish individual ownership. Status describes repository evidence, not a signed contribution record.")
add_table(["Task", "Work item", "Related evidence", "Status / follow-up"], [
    ("TS-01", "Requirements and actor/use-case baseline", "Problem Definition and supplied diagram.", "Inputs available; reconcile chatbot/AI scope."),
    ("TS-02", "Database and ERD", "MocMartDB_final.sql, ERD and JPA entities.", "Artifacts present; execute and verify deployed schema."),
    ("TS-03", "Authentication/access control", "AuthMB, AuthFilter, User/LoginLog.", "Source present; execute role/shift tests."),
    ("TS-04", "Storefront and customer shopping", "StorefrontMB, CompareMB, CartCheckoutMB and views.", "Source present; test stock/voucher/checkout boundaries."),
    ("TS-05", "Order processing and refunds", "OrderAdminMB, OrderFacade, OrderScheduleBean.", "Source present; test states and QR expiry timing."),
    ("TS-06", "Admin catalogue and content", "Product/Catalog/Voucher/BannerNews beans and views.", "Source present; test validation, campaigns and uploads."),
    ("TS-07", "Staff shift and payroll", "ShiftSalaryAdminMB, facades and entities.", "Source present; reconcile attendance/payroll rules."),
    ("TS-08", "AI product Auto-Fill", "ProductAiBean, LocalAiClientService, ProductAiServlet.", "Source present; verify with configured Ollama/model."),
    ("TS-09", "Chatbot, testing and release", "Chat entities, test cases and checklist.", "Chat UI/service and execution evidence not found.")
])

form("FORM 10 - TESTING DOCUMENT")
add("Execution status: not run while producing this report. These cases define a focused manual acceptance suite for configured SQL Server/GlassFish. Record actual result, environment, tester and evidence before sign-off.")
add_table(["ID", "Scenario / precondition", "Expected result", "Execution"], [
    ("TC-01", "Register unique username/email, then repeat identity.", "First succeeds; duplicate is rejected.", "Not run"),
    ("TC-02", "Sign in with invalid password and locked account.", "Sign-in fails; no session is created.", "Not run"),
    ("TC-03", "Staff sign-in inside and outside assigned shift.", "Outside shift rejected/logged; active shift permits sign-in.", "Not run"),
    ("TC-04", "Customer accesses admin route; Staff opens non-allowlisted route.", "Role filter redirects/denies access.", "Not run"),
    ("TC-05", "Search/filter catalogue and compare five products.", "Filters work; fifth comparison is refused.", "Not run"),
    ("TC-06", "Add unavailable/over-stock item including Buy 1 Get 1.", "Cart rejects when total stock needed exceeds inventory.", "Not run"),
    ("TC-07", "Apply valid and invalid vouchers (date, minimum, use limit, scope).", "Only valid voucher discount is applied/recalculated.", "Not run"),
    ("TC-08", "Two customers concurrently order the last stock.", "No negative inventory; conflicting order is rejected safely.", "Not run"),
    ("TC-09", "Move QR PENDING -> PREPARING without verified payment.", "Transition is rejected; verified QR can proceed.", "Not run"),
    ("TC-10", "Reject order; process cancellation/return/refund.", "Status, inventory, voucher use and audit timeline remain consistent.", "Not run"),
    ("TC-11", "Review another user's order or repeat a product/order review.", "Ineligible and duplicate attempts are rejected.", "Not run"),
    ("TC-12", "Save duplicate-name product or missing category/brand/negative amount.", "Validation prevents persistence.", "Not run"),
    ("TC-13", "Create overlapping active campaigns for one product.", "Database trigger rejects the overlap.", "Not run"),
    ("TC-14", "Refresh dashboard/payroll against known monthly data.", "Revenue/payroll/status/stock match independent expected values.", "Not run"),
    ("TC-15", "Auto-Fill with Ollama online, malformed output and service offline.", "Valid suggestions populate; invalid IDs rejected; errors visible; manual entry works.", "Not run"),
    ("TC-16", "Use interactive chatbot as Guest/Customer/Staff.", "Blocked until complete interface/service is implemented.", "Blocked")
])

form("FORM 11 - PROJECT REVIEW")
section("1. Review summary")
add("The repository contains a substantial supermarket web application with SQL Server schema and layered Jakarta EE implementation. Supplied use-case and ERD artifacts broadly align with catalogue, orders, accounts, content, workforce and reporting. This review is source inspection, not a runtime test or security audit.")
section("2. Strengths observed")
bullet("Order creation locks product rows and records order lines, promotion quantities, voucher usage and audit events.")
bullet("Role filtering and shift-aware Staff login are present; sensitive order transitions are guarded in the facade layer.")
bullet("SQL constraints/triggers reinforce uniqueness, valid states, rating bounds and promotion date integrity.")
bullet("Storefront supports product discovery, comparison, wishlist, persistent cart, news and customer reviews.")
bullet("Product Auto-Fill uses a local model, validates suggested category/brand IDs and retains manual entry.")
section("3. Gaps and risks")
add_table(["Finding", "Impact / action"], [
    ("UC06 chatbot", "Chat tables/allowlist do not establish a working chatbot. Implement/test UI/service or remove from scope."),
    ("AI scope in Form 1", "Voucher drafting, flash-sale and news drafting are not evidenced; reconcile requirements or implement."),
    ("Password reset", "Temporary password is displayed in-app rather than sent through a verified reset flow; replace before production."),
    ("Password hashing", "SHA-256 is not a password-specific adaptive hash; migrate to salted adaptive hashing."),
    ("Payments", "CARD is marked paid in application logic; no gateway was found. Treat payments as simulated until integration."),
    ("Review moderation", "New customer reviews are initialized as APPROVED while moderation exists; confirm intended policy."),
    ("Testing/deployment", "No build/database/runtime test was run for this report; attach reproducible logs and executed tests before sign-off.")
])
section("4. Review conclusion")
add("Core e-commerce and store-operation flows are represented in code. Do not describe the project as fully verified until database/deployment and Form 10 tests pass. Resolve chatbot and additional AI scope explicitly.")

form("FORM 12 - FINAL CHECK LIST")
add("Statuses are based on artifact/source inspection. Not verified means no execution evidence was produced here.")
add_table(["Checklist item", "Status", "Note"], [
    ("Cover page retained.", "Complete", "Original cover content/formatting retained."),
    ("Form 1 / Problem Definition retained.", "Complete", "Original section retained unchanged."),
    ("Main use-case diagram included.", "Complete", "Supplied diagram embedded in Form 2A."),
    ("ERD included.", "Complete", "Supplied ERD embedded in Form 6."),
    ("SQL checked against project copy.", "Complete", "SHA-256 hashes match."),
    ("Current source logic reviewed.", "Complete", "Core web, EJB, access-control, AI and order flows inspected."),
    ("Build/deployment on target runtime.", "Not verified", "Run Clean and Build/Run on configured GlassFish."),
    ("SQL executed on target SQL Server.", "Not verified", "Execute and confirm DDL, triggers, views and procedure."),
    ("Form 10 tests executed.", "Not verified", "Record result, tester, date and evidence."),
    ("Local AI environment configured.", "Conditional", "Requires Ollama and configured model."),
    ("UC06 interactive chatbot.", "Open item", "Not found in current source; implement or formally remove from scope."),
    ("Other AI drafting claims.", "Open item", "Not found in current source; reconcile with Form 1."),
    ("Payment provider integration.", "Open item", "CARD behavior appears simulated; not production payment."),
    ("Team/instructor approval and signatures.", "Pending", "Complete through project-team/instructor review.")
])
section("Source references")
add("Setup: README_SETUP.md. Database: database/MocMartDB_final.sql. Main web logic: AuthMB, StorefrontMB, CartCheckoutMB, OrderAdminMB, ProductAdminMB, ShiftSalaryAdminMB and DashboardMB. Business/data logic: OrderFacade, ProductAiBean, LocalAiClientService and JPA entities under mypack.ebeans.")


if not all(os.path.isfile(path) for path in (SOURCE, FORM6, USECASE, ERD)):
    raise FileNotFoundError("A required template, Form 6, or supplied diagram is missing.")
usecase_data = open(USECASE, "rb").read()
erd_data = open(ERD, "rb").read()


def register_namespaces(xml_data):
    for _, (prefix, uri) in ET.iterparse(__import__("io").BytesIO(xml_data), events=("start-ns",)):
        if not re.fullmatch(r"ns\d+", prefix or ""):
            ET.register_namespace(prefix or "", uri)


def relationship_id(rel_root):
    ids = [int(match.group(1)) for node in rel_root
           for match in [re.fullmatch(r"rId(\d+)", node.get("Id", ""))] if match]
    return f"rId{max(ids or [0]) + 1}"


with zipfile.ZipFile(SOURCE, "r") as template, zipfile.ZipFile(FORM6, "r") as form6:
    template_xml = template.read("word/document.xml")
    form6_xml = form6.read("word/document.xml")
    register_namespaces(template_xml)
    register_namespaces(form6_xml)

    template_root = ET.fromstring(template_xml)
    template_body = template_root.find(f"{{{W}}}body")
    if template_body is None:
        raise ValueError("Template document has no body.")
    original_body = list(template_body)
    form2a_index = next(
        (index for index, child in enumerate(original_body)
         if "CUSTOMER REQUIREMENTS SPECIFICATION (CRS)" in
         "".join(node.text or "" for node in child.iter(f"{{{W}}}t"))),
        None
    )
    if form2a_index is None:
        raise ValueError("Could not locate the Form 2A boundary in the template.")
    retained_prefix = original_body[:form2a_index]
    if not any("PROBLEM DEFINITION OF PROJECT" in
               "".join(node.text or "" for node in child.iter(f"{{{W}}}t"))
               for child in retained_prefix):
        raise ValueError("The template's Form 1 section was not found before Form 2A.")
    final_section = original_body[-1]
    if final_section.tag != f"{{{W}}}sectPr":
        raise ValueError("Could not locate the template's final section properties.")

    # Form 6 uses one embedded ERD image; confirm it is the separately supplied diagram.
    form6_rels_root = ET.fromstring(form6.read("word/_rels/document.xml.rels"))
    form6_rel_map = {node.get("Id"): node for node in form6_rels_root}
    form6_body = ET.fromstring(form6_xml).find(f"{{{W}}}body")
    if form6_body is None:
        raise ValueError("Form 6 document has no body.")
    form6_nodes = [copy.deepcopy(child) for child in list(form6_body)
                   if child.tag != f"{{{W}}}sectPr"]
    for node in form6_nodes:
        for parent in node.iter():
            for child in list(parent):
                if child.tag in (f"{{{W}}}headerReference", f"{{{W}}}footerReference"):
                    parent.remove(child)
    image_rel_targets = []
    for node in form6_nodes:
        for element in node.iter():
            for attr_name, rel_id in list(element.attrib.items()):
                if attr_name.startswith(f"{{{R}}}"):
                    relation = form6_rel_map.get(rel_id)
                    if relation is None or relation.get("Type") != f"{R}/image":
                        raise ValueError(f"Unsupported Form 6 relationship: {rel_id}")
                    target = relation.get("Target", "")
                    if not target.startswith("media/"):
                        raise ValueError(f"Unsupported Form 6 image target: {target}")
                    media_path = "word/" + target
                    media_data = form6.read(media_path)
                    if media_data != erd_data:
                        raise ValueError("Form 6's embedded ERD does not match the supplied ERD image.")
                    image_rel_targets.append((element, attr_name, media_data))
    if len(image_rel_targets) != 1:
        raise ValueError("Expected exactly one embedded ERD image in Form 6.")

    rels_root = ET.fromstring(template.read("word/_rels/document.xml.rels"))
    usecase_rel = relationship_id(rels_root)
    ET.SubElement(rels_root, f"{{{PKG_REL}}}Relationship", {
        "Id": usecase_rel, "Type": f"{R}/image", "Target": "media/mocmart_usecase.jpg"
    })
    form6_image_rel = relationship_id(rels_root)
    ET.SubElement(rels_root, f"{{{PKG_REL}}}Relationship", {
        "Id": form6_image_rel, "Type": f"{R}/image", "Target": "media/mocmart_erd.png"
    })
    for element, attr_name, _ in image_rel_targets:
        element.set(attr_name, form6_image_rel)

    content = "".join(blocks)
    content = content.replace(
        "USECASE_IMAGE",
        image_xml(usecase_rel, "MocMart main use-case diagram", usecase_data, "jpg", 5.55, 90001)
    )
    marker = '<w:p><w:r><w:t>FORM6_CONTENT</w:t></w:r></w:p>'
    content = content.replace("FORM6_CONTENT", marker)
    fragment = ET.fromstring(
        f'<w:body xmlns:w="{W}" xmlns:r="{R}" '
        'xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" '
        'xmlns:pic="http://schemas.openxmlformats.org/drawingml/2006/picture" '
        'xmlns:wp="http://schemas.openxmlformats.org/drawingml/2006/wordprocessingDrawing">'
        + content + "</w:body>"
    )
    marker_index = next(
        (index for index, child in enumerate(fragment)
         if "FORM6_CONTENT" in "".join(node.text or "" for node in child.iter(f"{{{W}}}t"))),
        None
    )
    if marker_index is None:
        raise ValueError("Could not locate the Form 6 insertion point.")
    fragment.remove(list(fragment)[marker_index])
    page_break = ET.fromstring(f'<w:p xmlns:w="{W}"><w:r><w:br w:type="page"/></w:r></w:p>')
    form6_heading = ET.fromstring(
        f'<w:p xmlns:w="{W}"><w:pPr><w:spacing w:after="180" w:line="300" w:lineRule="auto"/>'
        '<w:keepNext/></w:pPr><w:r><w:rPr><w:sz w:val="32"/><w:szCs w:val="32"/>'
        '<w:rFonts w:ascii="Times New Roman" w:hAnsi="Times New Roman"/><w:b/>'
        '<w:color w:val="1F4E78"/></w:rPr><w:t>FORM 6 - DATABASE DESIGN DOCUMENT</w:t></w:r></w:p>'
    )
    form6_content = [page_break, form6_heading] + form6_nodes
    for offset, node in enumerate(form6_content):
        fragment.insert(marker_index + offset, node)

    template_body.clear()
    for node in retained_prefix:
        template_body.append(node)
    for node in list(fragment):
        template_body.append(node)
    template_body.append(final_section)

    types_root = ET.fromstring(template.read("[Content_Types].xml"))
    existing_extensions = {node.get("Extension", "").lower() for node in types_root}
    for extension, mime in (("jpg", "image/jpeg"), ("png", "image/png")):
        if extension not in existing_extensions:
            ET.SubElement(types_root, f"{{{CT}}}Default", {
                "Extension": extension, "ContentType": mime
            })

    document_bytes = ET.tostring(template_root, encoding="utf-8", xml_declaration=True)
    relationships_bytes = ET.tostring(rels_root, encoding="utf-8", xml_declaration=True)
    content_types_bytes = ET.tostring(types_root, encoding="utf-8", xml_declaration=True)

    os.makedirs(os.path.dirname(OUTPUT), exist_ok=True)
    with zipfile.ZipFile(OUTPUT, "w", compression=zipfile.ZIP_DEFLATED, compresslevel=6) as report:
        for item in template.infolist():
            if item.filename == "word/document.xml":
                data = document_bytes
            elif item.filename == "word/_rels/document.xml.rels":
                data = relationships_bytes
            elif item.filename == "[Content_Types].xml":
                data = content_types_bytes
            else:
                data = template.read(item.filename)
            report.writestr(item, data)
        report.writestr("word/media/mocmart_usecase.jpg", usecase_data)
        report.writestr("word/media/mocmart_erd.png", erd_data)

with zipfile.ZipFile(OUTPUT, "r") as report:
    bad = report.testzip()
    if bad:
        raise ValueError("DOCX ZIP integrity failure: " + bad)
    root = ET.fromstring(report.read("word/document.xml"))
    body = root.find(f"{{{W}}}body")
    visible = "".join(node.text or "" for node in root.iter(f"{{{W}}}t"))
    for required in ("FORM 2A", "FORM 2B", "FORM 3", "FORM 4", "FORM 5", "FORM 6",
                     "FORM 7", "FORM 8", "FORM 9", "FORM 10", "FORM 11", "FORM 12",
                     "UC06 Chat with AI Chatbot", "Figure 1.", "DATABASE DESIGN DOCUMENT",
                     "ProductPromotion", "ChatMessage", "NewsProduct"):
        if required not in visible:
            raise ValueError("Expected content missing: " + required)
    if "Symphony IT Courses" in visible:
        raise ValueError("Unrelated sample content remains in report body.")
    if sum(1 for node in body.iter(f"{{{W}}}tbl")) < 23:
        raise ValueError("Form 6 tables were not all included in the report.")
    relationships = ET.fromstring(report.read("word/_rels/document.xml.rels"))
    targets = {node.get("Target") for node in relationships}
    if "media/mocmart_usecase.jpg" not in targets or "media/mocmart_erd.png" not in targets:
        raise ValueError("A supplied diagram relationship is missing from the DOCX.")
    if "word/media/mocmart_usecase.jpg" not in report.namelist() or "word/media/mocmart_erd.png" not in report.namelist():
        raise ValueError("A supplied diagram is missing from the DOCX.")
    retained_text = "".join(
        node.text or "" for child in list(body)[:25] for node in child.iter(f"{{{W}}}t")
    )
    if "PROBLEM DEFINITION OF PROJECT" not in retained_text:
        raise ValueError("The original Form 1 was not retained.")

print("Created:", OUTPUT)
print("Bytes:", os.path.getsize(OUTPUT))
print("Verified: cover/Form 1 retained; Forms 2A-12 included; original Form 6 and diagrams included; ZIP/XML valid.")
