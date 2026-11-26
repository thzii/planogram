#!/usr/bin/env python3
"""Generate the full Vietnamese database specification from the checked EER inventory."""
from pathlib import Path
import json
import re

ROOT=Path(__file__).resolve().parents[2]
OUT=ROOT/'docs/diagrams'
m=json.loads((OUT/'retailvision-eerd-inventory.json').read_text())
tables=m['sql']; fks=m['foreign_keys']; classes=m['java_classes']

purposes={
    'organization':'Tổ chức/khách hàng sử dụng hệ thống; là phạm vi phân tách dữ liệu nghiệp vụ. Lưu thông tin liên hệ, gói TRIAL/PREMIUM và trạng thái tổ chức.',
    'store':'Cửa hàng thuộc đúng một tổ chức. Lưu mã, địa chỉ, vùng, tọa độ và thông tin chủ cửa hàng. StoreCode chỉ duy nhất trong cùng OrgID.',
    'user':'Tài khoản truy cập, danh tính và vai trò. Username duy nhất toàn hệ thống; mật khẩu lưu dạng hash. OrgID cho phép NULL để hỗ trợ SYSTEM_ADMIN. Role khác với gói subscription của tổ chức.',
    'user_store':'Thực thể kết hợp biểu diễn phân công tài khoản vào cửa hàng. Một người dùng có thể được gán nhiều cửa hàng và một cửa hàng có thể có nhiều người dùng. Khóa ghép (UserID, StoreID) không cho lặp một cặp phân công; AssignedBy là người thực hiện việc gán, khác UserID là người được gán.',
    'brand':'Danh mục thương hiệu dùng chung, không sở hữu OrgID. BrandName duy nhất. Sản phẩm có thể chưa được gán thương hiệu.',
    'category':'Danh mục loại sản phẩm dùng chung, không sở hữu OrgID. CategoryName duy nhất. Sản phẩm có thể chưa được gán danh mục.',
    'product':'Danh mục SKU của một tổ chức. SKU_Code duy nhất trong tổ chức; Barcode không được khai báo unique. Lưu thumbnail và các thông tin mô tả; các ảnh tham chiếu được chuẩn hóa ở product_image.',
    'product_image':'Ảnh tham chiếu của một sản phẩm, gồm URL và object key lưu trữ, loại tệp, kích thước và trạng thái xử lý. Một sản phẩm có thể có nhiều ảnh. Không có OrgID riêng: phạm vi tổ chức đi qua ProductID.',
    'product_image_embedding':'Vector đặc trưng của một ảnh theo một hợp đồng mô hình cụ thể. Unique ghép gồm ProductImageID, ModelName, ModelVersion, EmbeddingType và PreprocessingVersion. Lưu dữ liệu vector trực tiếp hoặc tham chiếu; có CreatedAt/CreatedBy, không có UpdatedAt/UpdatedBy trong schema.',
    'planogram':'Mẫu bố trí trưng bày của một cửa hàng, có mã, khu vực, thời hạn và trạng thái. Code duy nhất trong cửa hàng. CreatedBy bắt buộc; UpdatedBy tùy chọn. OrgID được suy qua StoreID, không tồn tại như cột riêng.',
    'planogram_product':'Block sản phẩm trong planogram: giữ số lượng kỳ vọng và vị trí hàng/thứ tự. Có PlanogramProductID riêng. Cặp (PlanogramID, ProductID) chỉ có index, không unique: cùng một sản phẩm có thể xuất hiện ở nhiều block trong một planogram.',
    'user_session':'Phiên đăng nhập và refresh token. Lưu hash của token, ngày hết hạn, thời điểm thu hồi và thông tin thiết bị. Đây không phải phiên kiểm tra ảnh ANALYSIS_SESSION.',
    'password_reset_token':'Yêu cầu đặt lại mật khẩu của tài khoản, lưu TokenHash duy nhất, hạn sử dụng, thời điểm dùng và thời điểm yêu cầu. Không lưu token thô.',
    'organization_registration':'Yêu cầu đăng ký tổ chức trước khi được xét duyệt. Lưu thông tin người liên hệ, gói yêu cầu, trạng thái và kết quả duyệt. Không có OrgID nên không vẽ quan hệ trực tiếp đến organization từ việc trùng tên tổ chức.',
}
object_purposes={
    'PlanogramConfig':'Collection PLANOGRAM_CONFIG lưu cấu hình linh hoạt bổ sung cho planogram SQL: layout, sản phẩm đối thủ, KPI và mục tiêu. Tra cứu theo PlanogramID và OrgID; source có ý định một config cho một planogram nhưng chưa khai báo unique index MongoDB cho cặp này.',
    'AnalysisSession':'Collection ANALYSIS_SESSION lưu một lần kiểm tra ảnh, trạng thái xử lý, kết quả nhận diện và tuân thủ, hình học vùng kiểm tra cùng các snapshot. _id là khóa document; SessionID là mã nghiệp vụ UUID của phiên kiểm tra, không phải user_session.SessionID.',
    'UserAnnotation':'Collection USER_ANNOTATION lưu chú thích/chỉnh sửa người dùng cho phiên kiểm tra: bbox, SKU gợi ý, người chú thích, người duyệt và trạng thái. Các ID là tham chiếu logic, không có FK xuyên MariaDB–MongoDB.',
    'SystemAuditLog':'Collection SYSTEM_AUDIT_LOG lưu hành động, người thực hiện, đối tượng tác động, trạng thái trước/sau và thời gian. TargetEntity là mô tả động; không suy diễn một FK cố định đến bảng cụ thể.',
    'PlanogramLayout':'Thuộc tính phức hợp Layout trong PLANOGRAM_CONFIG, gồm số hàng và số cột.',
    'SessionContext':'Ngữ cảnh của phiên phân tích: tổ chức, người thực hiện, cửa hàng và planogram. AnalysisSession.getOrgId() đọc từ Context.OrgID; không có một field OrgID cấp gốc độc lập.',
    'MediaAsset':'Các URL ảnh gốc/ảnh kết quả cùng kích thước tệp, kích thước ảnh và cảnh báo chất lượng.',
    'InspectionSnapshot':'Snapshot đầu vào được chụp trước khi enqueue kiểm tra. Giữ dữ liệu cửa hàng, planogram, layout, các block sản phẩm, đối thủ và KPI tại thời điểm tạo phiên; kết quả lịch sử không phụ thuộc việc danh mục bị sửa sau đó.',
    'LayoutSnapshot':'Bản sao số hàng và số cột trong snapshot đầu vào, khác kiểu PlanogramLayout dù có cùng tên trường.',
    'ProductBlockSnapshot':'Bản sao một block planogram, gồm ID block, ID/mã/tên SKU, số lượng và vị trí kỳ vọng.',
    'DetectedObject':'Một đối tượng YOLO đã phát hiện, có ObjectID, kết quả nhận diện ProductID, vị trí, độ tương tự/độ tin cậy và trạng thái tuân thủ. ObjectID là mã đối tượng trong kết quả, không phải khóa của collection riêng.',
    'SessionKpiResult':'Kết quả một loại KPI, gồm điểm, số vi phạm và danh sách chi tiết vi phạm.',
    'ViolationDetail':'Một vi phạm: loại, mô tả và ObjectID gây ra vi phạm trong cùng kết quả phân tích.',
    'MetricLog':'Một chỉ số theo thương hiệu/danh mục: giá trị thực tế, kỳ vọng và chênh lệch.',
    'BrandSummary':'Tổng hợp facing theo tên thương hiệu và danh sách thống kê theo danh mục. Tên thương hiệu được lưu như dữ liệu báo cáo; không phải FK BrandID.',
    'CategoryFacing':'Một mục thống kê facing theo tên danh mục trong BrandSummary.',
    'ComplianceResult':'Snapshot đầy đủ của bộ so sánh planogram: phiên bản, phạm vi điểm, trạng thái, tổng số block, điểm số lượng, số lượng thiếu/thừa/không biết, giới hạn đánh giá và các danh sách chi tiết. Là object nhúng, không phải collection độc lập.',
    'ProductResult':'Kết quả tổng hợp của một SKU: kỳ vọng, quan sát, vị trí, số lượng thiếu/thừa và trạng thái bố trí.',
    'ExpectedBlockResult':'Trạng thái của một block kỳ vọng: ID block, dữ liệu sản phẩm, vị trí, số lượng, khả năng đánh giá và block quan sát được ghép.',
    'ObservedBlockResult':'Một block quan sát: SKU, hàng/nhóm/thứ tự suy ra, số lượng, các ObjectID, bbox và block kỳ vọng được ghép.',
    'BoundingBoxSnapshot':'Bản sao tọa độ x, y, w, h trong kết quả block; không có ID riêng và không là thực thể yếu độc lập.',
    'MatchedBlockResult':'Kết quả ghép một block kỳ vọng với một block quan sát: SKU, vị trí hai phía, trạng thái và lý do.',
}
meanings={
    'CreatedAt':'Thời điểm tạo.', 'UpdatedAt':'Thời điểm cập nhật gần nhất.',
    'CreatedBy':'Tài khoản tạo bản ghi.', 'UpdatedBy':'Tài khoản sửa bản ghi gần nhất.',
    'IsActive':'Cờ đang hoạt động; hỗ trợ vô hiệu hóa bản ghi.',
    'OrgName':'Tên tổ chức.', 'ContactName':'Tên người liên hệ.', 'ContactEmail':'Email liên hệ.', 'ContactPhone':'Điện thoại liên hệ.',
    'SubscriptionPlan':'Gói thuê bao của tổ chức.', 'StoreCode':'Mã cửa hàng trong tổ chức.', 'StoreName':'Tên cửa hàng.',
    'Address':'Địa chỉ cửa hàng.', 'Region':'Vùng/khu vực.', 'GPS_Lat':'Vĩ độ.', 'GPS_Long':'Kinh độ.',
    'OwnerName':'Tên chủ cửa hàng.', 'OwnerPhone':'Số điện thoại chủ cửa hàng.',
    'Role':'Vai trò phân quyền.', 'Username':'Tên đăng nhập.', 'PasswordHash':'Hash mật khẩu.',
    'FullName':'Họ tên tài khoản.', 'Email':'Email tài khoản.', 'Phone':'Điện thoại tài khoản.',
    'LastLoginAt':'Lần đăng nhập gần nhất.', 'AssignedAt':'Thời điểm phân công.',
    'AssignedBy':'Tài khoản thực hiện việc phân công.', 'BrandName':'Tên thương hiệu.',
    'CategoryName':'Tên danh mục.', 'Description':'Nội dung mô tả.', 'SKU_Code':'Mã SKU trong tổ chức.',
    'ProductName':'Tên sản phẩm.', 'Barcode':'Mã vạch, chưa có unique constraint.',
    'ThumbnailURL':'URL ảnh đại diện.', 'ThumbnailObjectKey':'Object key của ảnh đại diện.',
    'ImageURL':'URL ảnh tham chiếu.', 'ObjectKey':'Khóa tệp trong object storage.',
    'OriginalFileName':'Tên tệp gốc.', 'MimeType':'Kiểu MIME.', 'FileSizeBytes':'Kích thước tệp tính bằng byte.',
    'ModelName':'Tên kiến trúc/model trích đặc trưng.', 'ModelVersion':'Phiên bản/ref của model.',
    'EmbeddingType':'Loại vector đặc trưng.', 'VectorDimension':'Số chiều vector.',
    'EmbeddingData':'Dữ liệu vector được lưu.', 'VectorRef':'Tham chiếu vector ngoài nếu sử dụng.',
    'PreprocessingVersion':'Phiên bản tiền xử lý ảnh.', 'Code':'Mã planogram trong cửa hàng.',
    'Name':'Tên planogram.', 'ZoneCode':'Mã khu vực trưng bày.', 'ZoneName':'Tên khu vực trưng bày.',
    'ValidFrom':'Ngày bắt đầu hiệu lực.', 'ValidTo':'Ngày kết thúc hiệu lực, có thể không giới hạn.',
    'ExpectedQuantity':'Số lượng sản phẩm kỳ vọng tại block.', 'ExpectedRow':'Hàng kỳ vọng, đánh số từ 1 theo quy ước ứng dụng.',
    'ExpectedOrder':'Thứ tự block trên hàng, đánh số từ 1 theo quy ước ứng dụng.',
    'ExpectedPosition':'Mô tả vị trí bổ sung.', 'RefreshTokenHash':'Hash refresh token.',
    'ExpiresAt':'Thời điểm hết hạn.', 'RevokedAt':'Thời điểm thu hồi phiên.', 'DeviceInfo':'Thông tin thiết bị/phiên.',
    'TokenHash':'Hash token đặt lại mật khẩu.', 'UsedAt':'Thời điểm token đã được dùng.', 'RequestedAt':'Thời điểm yêu cầu.',
    'RequestedPlan':'Gói thuê bao được yêu cầu.', 'ReviewedBy':'Tài khoản duyệt.',
    'ReviewedAt':'Thời điểm duyệt.', 'RejectionReason':'Lý do từ chối.',
}

def esc(s):return str(s).replace('|','\\|').replace('\n',' ')
def item(s):return '`'+esc(s)+'`'
def field_note(name,typ):
    child=re.sub(r'^List<(.*)>$',r'\1',typ)
    if child in classes and not classes[child]['collection']:
        return ('Danh sách ' if typ.startswith('List<') else 'Object ')+item(child)+'; xem định nghĩa embedded bên dưới.'
    if typ=='Map<String, Object>':return 'Map khóa động; source không khai báo tập field con cố định.'
    if name=='_id':return 'Khóa định danh document MongoDB.'
    if typ.startswith('List<'):return 'Danh sách giá trị '+item(child)+'.'
    return meanings.get(name,'Tên trường và kiểu dữ liệu theo đúng model nguồn; tham chiếu ID được liệt kê ở mục liên kết logic.' if name.lower().endswith(('id','ids')) else '')

lines=['# Đặc tả database RetailVision — bản final', '',
       'Tài liệu mô tả model database hiện hành trong source và đi kèm [bản final draw.io](retailvision-eerd.drawio). Không trộn schema legacy vào model đang dùng. Chưa thực hiện kiểm kê dữ liệu của database đang chạy.', '',
       '## 1. Kiến trúc và phạm vi', '',
       '- **MariaDB:** 14 bảng, 152 cột và 35 khóa ngoại; lưu tài khoản, tổ chức, cửa hàng, danh mục, planogram và dữ liệu tham chiếu ảnh/vector.',
       '- **MongoDB:** 4 collection với 50 field cấp gốc; 18 kiểu object nhúng với 151 field khai báo, lưu layout và kết quả phân tích linh hoạt.',
       '- **Object storage:** URL/object key trỏ tới tệp ảnh; không có entity MinIO độc lập trong schema.',
       '- SQL dùng kiểu, nullability, mặc định, PK, FK, unique/index theo `database/schema.sql`. Mongo dùng tên `@Field`, hoặc tên Java nếu không có annotation.', '',
       '## 2. Định danh, thực thể yếu và ký pháp EER', '',
       '**Mô hình khái niệm và PK kỹ thuật của SQL được phân biệt rõ.** FK bắt buộc không tự làm một thực thể yếu; ID kỹ thuật cũng không ngăn mô hình khái niệm chọn định danh theo khóa nghiệp vụ của chủ. Bản EERD này chọn PRODUCT theo `(OrgID, SKU_Code)` và PLANOGRAM theo `(StoreID, Code)`, có cơ sở từ unique constraint và NOT NULL hiện có. Không thay đổi schema.', '',
       '| Khái niệm | Điều kiện / ký pháp | Áp dụng cho source này |',
       '| --- | --- | --- |',
       '| Khóa chính | Gạch chân liền thuộc tính định danh | Các ID riêng; cả UserID và StoreID của user_store. |',
       '| Khóa ghép | Nhiều thuộc tính cùng tạo một khóa đầy đủ | user_store: (UserID, StoreID). |',
       '| Thực thể kết hợp | Biểu diễn một mối liên hệ có dữ liệu riêng | user_store; planogram_product còn giữ ID block riêng. |',
       '| Thực thể yếu cổ điển | Chữ nhật đôi; định danh cần khóa chủ + khóa bộ phận | PRODUCT dưới ORGANIZATION; PLANOGRAM dưới STORE theo lựa chọn khóa nghiệp vụ của mô hình khái niệm. |',
       '| Quan hệ định danh | Hình thoi đôi nối chủ với thực thể yếu | ORGANIZATION–Owns–PRODUCT và STORE–Uses–PLANOGRAM. Phía yếu nối đôi do tham gia toàn phần. |',
       '| Khóa bộ phận (partial key) | Gạch chân đứt; chỉ phân biệt các thực thể yếu trong cùng một chủ | PRODUCT.SKU_Code và PLANOGRAM.Code. Cả hai ghép với khóa chủ tạo định danh unique, NOT NULL trong SQL. |',
       '| Tham gia bộ phận / toàn phần | Đường đơn / đôi giữa entity và diamond | Bên con bắt buộc khi FK NOT NULL; bên cha không bị FK buộc phải có con. |', '',
       '**user_store** không có số thứ tự hay discriminator riêng chỉ duy nhất trong một chủ: khóa là hai FK cùng định danh một cặp phân công. Bản final biểu diễn nó là thực thể kết hợp có khóa ghép. Một mô hình khái niệm khác có thể diễn tả sự phụ thuộc định danh với nhiều chủ, nhưng phải tuyên bố quy ước đó; ở đây không sáng tạo thêm một partial key để có gạch đứt.', '',
       '**planogram_product**, **product_image**, **product_image_embedding**, **user_session** và **password_reset_token** đều có ID riêng. ExpectedRow/ExpectedOrder không phải khóa bộ phận của block: unique constraint trên cặp này không có trong schema. Các object MongoDB nhúng là thuộc tính phức hợp/list, không được biến thành weak entity độc lập.', '',
       '`ProductID` và `PlanogramID` vẫn được giữ như thuộc tính kỹ thuật, tooltip ghi rõ surrogate PK. Các bảng/từ điển bên dưới và trang tham chiếu FK giữ PK vật lý; không coi những ID kỹ thuật này là khóa khái niệm độc lập trong hai entity yếu. Tham khảo ký pháp: [Database System Concepts](https://www.db-book.com/Previous-editions/db4/slide-dir/ch2-2.pdf). Shape/weak-key dùng kiểu native của [draw.io Entity Relation library](https://github.com/jgraph/drawio/blob/dev/src/main/webapp/js/diagramly/sidebar/Sidebar-ER.js).', '',
       'Trong bản final, mọi thuộc tính cùng phía dùng đúng một điểm chung ở giữa cạnh entity. Mỗi nhánh thuộc tính là một đoạn thẳng tới oval riêng; các điểm fan chung không mang ý nghĩa quan hệ dữ liệu mới. Các đường quan hệ gấp khúc để né mọi entity và thuộc tính; bố cục theo nhánh nghiệp vụ, không theo lưới đều.', '',
       '## 3. Tổ chức, sở hữu và toàn vẹn', '',
       '- store và product thuộc organization qua OrgID bắt buộc. user.OrgID nullable; source hỗ trợ SYSTEM_ADMIN không gắn tổ chức.',
       '- brand và category là danh mục chung, không chứa OrgID. planogram thuộc tổ chức gián tiếp qua store. product_image và embedding gián tiếp qua product.',
       '- user_store và planogram_product nối nhiều bảng. FK đơn không tự bảo đảm các phía thuộc cùng tổ chức; phạm vi truy cập/nghiệp vụ cần được kiểm tra tại service.',
       '- Các cột audit CreatedBy/UpdatedBy là vai trò người thao tác, khác quan hệ sở hữu tổ chức. CreatedAt/UpdatedAt kế thừa được trải ra trên từng bảng có các cột đó.',
       '- Source dùng các cờ/trạng thái hoạt động để vô hiệu hóa bản ghi. FK ON DELETE RESTRICT/SET NULL không đồng nghĩa xóa cascade hoặc tự xóa dữ liệu lịch sử.', '',
       '## 4. Từ điển toàn bộ 14 bảng MariaDB', '']
for n,t in tables.items():
    lines += [f'### {n}', '',purposes[n], '',
              '**PK:** '+', '.join(item(x) for x in t['pk'])+'.', '',
              '| Cột | Kiểu | NULL | Vai trò khóa | Mặc định / cập nhật tự động | Ý nghĩa |',
              '| --- | --- | --- | --- | --- | --- |']
    for f in t['fields']:
        name=f['name']; roles=[];note=meanings.get(name,'')
        if name in t['pk']:
            roles.append('PK');note=note or ('Thành phần định danh cặp phân công.' if n=='user_store' else 'Định danh duy nhất của bản ghi.')
        targets=[fk for fk in fks if fk['child']==n and fk['column']==name]
        if targets:
            roles.append('FK');note+=((' ' if note else '')+'Tham chiếu '+', '.join(item(fk['parent']+'.'+fk['parent_column']) for fk in targets)+'.')
        for key,cols in t['unique'].items():
            if name in cols:roles.append('UQ: '+key)
        suffix=re.search(r'\bDEFAULT\s+(.+)$',f['definition'])
        default=suffix[1] if suffix else ('ON UPDATE CURRENT_TIMESTAMP' if 'ON UPDATE' in f['definition'] else '—')
        if name=='Status':note='Trạng thái theo tập ENUM của bảng.'
        lines.append('| '+' | '.join([item(name),item(f['type']),'Có' if f['nullable'] else 'Không',esc('; '.join(roles)) or '—',item(default) if default!='—' else default,esc(note)])+' |')
    if t['unique']:
        lines += ['', '**Unique constraints:**']
        lines += ['- '+item(key)+': ('+', '.join(item(col) for col in cols)+').' for key,cols in t['unique'].items()]
    if t['indexes']:
        lines += ['', '**Index không unique:**']
        lines += ['- '+item(key)+': ('+', '.join(item(col) for col in cols)+').' for key,cols in t['indexes'].items()]
    lines += ['']

lines += ['## 5. Toàn bộ 35 quan hệ SQL', '',
          'Mỗi dòng là một FK thực. Bội số tối đa là 1 ở cha và N ở con. Bên cha tham gia bộ phận vì FK không yêu cầu tồn tại ít nhất một con; bên con tham gia toàn phần khi cột FK không nullable.', '',
          '| Constraint | Cột con → khóa cha | Cha : con | Con bắt buộc? | ON UPDATE | ON DELETE |',
          '| --- | --- | --- | --- | --- | --- |']
for fk in fks:
    nullable=next(f['nullable'] for f in tables[fk['child']]['fields'] if f['name']==fk['column'])
    lines.append('| '+' | '.join([item(fk['name']),item(fk['child']+'.'+fk['column'])+' → '+item(fk['parent']+'.'+fk['parent_column']),'1 : N','Không — đường đơn' if nullable else 'Có — đường đôi',fk['on_update'],fk['on_delete']])+' |')

lines += ['', '## 6. Toàn bộ 4 collection MongoDB và 18 kiểu embedded', '',
          'Nullability của các field MongoDB không được khai báo như SQL NOT NULL trong các class này. `_id` là document key; các field mang hậu tố ID khác không tự có unique index. Kiểu list là thuộc tính đa trị, kiểu class là thuộc tính phức hợp. Map<String, Object> có khóa động.', '']
docs=[(n,c) for n,c in classes.items() if c['collection']]
emb=[(n,c) for n,c in classes.items() if not c['collection']]
for heading,models in [('Collection',docs),('Embedded object',emb)]:
    for name,c in models:
        title=c['collection'] or name
        lines += [f'### {heading}: {title}', '',object_purposes[name], '',
                  'Source: '+item(c['source'])+'.', '',
                  '| Field lưu trữ | Kiểu model | Ghi chú |','| --- | --- | --- |']
        for f in c['fields']:
            lines.append('| '+item(f['name'])+' | '+item(f['type'])+' | '+esc(field_note(f['name'],f['type']))+' |')
        lines += ['']

lines += ['## 7. Liên kết ID logic và snapshot', '',
          'Các liên kết dưới đây không có FK cưỡng chế xuyên database. Việc một field chứa ID không chứng minh tính tồn tại, duy nhất hoặc participation bắt buộc. ID trong snapshot là giá trị lịch sử; không tự cập nhật khi bản ghi gốc đổi.', '',
          '| Nơi giữ ID | Đối tượng được tham chiếu |','| --- | --- |']
for src,field,dst,key in m['logical_references']:
    lines.append('| '+item(src+'.'+field)+' | '+item(dst+'.'+key)+' |')
lines += ['', '## 8. Kế thừa và các điểm cần phân biệt', '',
          '- ISA USER là mô hình khái niệm total/disjoint suy từ Role NOT NULL: SYSTEM_ADMIN, ADMIN, SALES_MANAGER, FIELD_AGENT. Chỉ có một bảng user; các subtype không phải bốn bảng mới.',
          '- BaseEntity và OrganizationOwnedEntity là mapped superclass, không phải bảng. UserStoreId là EmbeddedId được trải ra UserID và StoreID.',
          '- Unique constraint ở SQL được nêu rõ trong từng bảng. PlanogramConfig chưa có unique index MongoDB dù service tra theo PlanogramID/OrgID.',
          '- Nhận diện đối thủ/custom KPI có thể được lưu dưới dạng cấu hình hoặc snapshot; có field lưu không chứng minh toàn bộ quy tắc đã được thuật toán thực thi.',
          '- Không có bảng subcategory, competitor_product, organization_store, organization_usage trong schema hiện hành. Các tên này xuất hiện trong dump legacy không được thêm lại vào final.', '',
          '## 9. Kiểm tra bản final', '',
          'Generator đối chiếu JPA và schema, khai báo Java, từng thuộc tính trên XML, toàn bộ 35 FK, bội số 1/N, một/hai đường participation, gạch chân PK, vị trí shape và đúng một điểm thuộc tính trên mỗi cạnh entity. Kiểm tra cả 12 trang để không có đoạn dây bị một entity, oval thuộc tính hoặc diamond khác che. [Bảng kiểm kê chi tiết](retailvision-eerd-coverage.md) và [inventory JSON](retailvision-eerd-inventory.json) được tạo cùng bản draw.io.', '',
          'Tái tạo: chạy `python3 scripts/diagrams/build_eerd.py`, `python3 scripts/diagrams/export_eerd_preview.py` và `python3 scripts/diagrams/describe_database.py` từ thư mục project.', '']
(OUT/'DATABASE_DESCRIPTION.md').write_text('\n'.join(lines))
assert len(tables)==14 and len(docs)==4 and len(emb)==18
assert sum(len(t['fields']) for t in tables.values())==152
assert sum(len(c['fields']) for _,c in docs)==50
assert sum(len(c['fields']) for _,c in emb)==151
print('Wrote complete database description: 14 tables, 4 collections, 18 embedded types, 353 fields, 35 SQL FKs.')
