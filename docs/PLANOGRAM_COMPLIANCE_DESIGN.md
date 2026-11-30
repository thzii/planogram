# Thiết kế đánh giá tuân thủ planogram

Thiết kế đích cho RetailVision, ngày 27 tháng 11 năm 2026. Kết quả gồm điểm
tuân thủ theo facing, các chỉ số thành phần, kết luận nghiệp vụ và bằng chứng
cho từng lỗi. Điểm 100% chỉ dẫn đến kết luận Đạt khi mọi điều kiện bắt buộc đã
được kiểm chứng.

Code hiện dùng `planogram-audit-v4` cho các phiên mới: đã triển khai chính sách
có kiểu, xác nhận phạm vi ảnh gắn với người dùng và thời gian, kết quả từng rule,
ba kết luận nghiệp vụ, facing chính xác hoặc tối thiểu, ngoại lệ sản phẩm,
adjacency, ghép SKU lặp có kiểm tra mơ hồ, kiểm tra callback, lịch sử và dashboard.
Giới hạn upload là 20 MiB mỗi ảnh. Kết quả cũ giữ nguyên công thức và nhãn.

Phạm vi ảnh hiện do người kiểm tra xác nhận khi tạo phiên; chưa có mô hình tự
xác minh toàn bộ kệ, tọa độ ô chuẩn, OCR giá hoặc đo chiều rộng. Chưa có luồng
sửa kết quả sau hoàn tất hoặc báo cáo hiện trạng chỉ lấy phiên mới nhất mỗi
khu vực. Các phần này trong thiết kế bên dưới là hướng mở rộng, không được trình
bày như tính năng đã triển khai.

## Phạm vi và cơ sở lựa chọn

Không có công thức tuân thủ chung bắt buộc cho mọi retailer. Chương trình audit
cần công bố tiêu chí, mẫu số, cách xử lý bằng chứng thiếu và điều kiện đạt.
[Clobotics](https://clobotics.com/resources/insights/planogram-compliance-measure-improve-in-store-execution/)
mô tả cách chấm theo vị trí, facing, adjacency, không gian và quy tắc riêng,
cũng như cách dùng điểm theo rule hoặc trọng số. RetailVision chọn điểm facing
làm chỉ số chính và dùng điều kiện bắt buộc để đưa ra kết luận; không tự gán
trọng số kinh doanh khi chưa có thỏa thuận.

Đối tượng đánh giá là một khu vực kệ được xác định trong một cửa hàng, theo
đúng planogram đang có hiệu lực tại thời điểm tạo phiên. Hàng trên khu vực kệ
bên cạnh không tham gia tính điểm. Phiên bản planogram, danh sách SKU, cách
hiểu facing, phạm vi ảnh và chính sách đánh giá phải được đóng băng cùng phiên.

## Dữ liệu đầu vào và chính sách mặc định

Một facing là một mặt sản phẩm hướng ra người mua. Sản phẩm nằm sâu phía sau
không cộng facing. SKU có nhiều vị trí được lưu thành nhiều block có ID riêng.
Mỗi block cần SKU, tầng, thứ tự và số facing nguyên dương. Giá trị null hoặc 0
không đại diện cho một block bắt buộc hợp lệ trong chính sách mới.

Mặc định dùng chính sách `strict-relative-v1` sau đây. Đây là lựa chọn thiết kế
của RetailVision, không phải ngưỡng được công bố là chuẩn ngành.

| Thuộc tính | Mặc định |
| --- | --- |
| Đơn vị số lượng | Facing nhìn thấy từ phía khách |
| Vị trí | Đúng tầng và thứ tự tương đối |
| Facing của từng block | Đúng bằng số yêu cầu |
| SKU bắt buộc | Mọi SKU trong planogram |
| SKU ngoài planogram được phép | Không có; cho phép khai báo danh sách ngoại lệ |
| Facing dư | Vi phạm yêu cầu số lượng chính xác |
| Adjacency | Chỉ áp dụng các quan hệ đứng cạnh được khai báo rõ |
| Sản phẩm chưa nhận diện | Cần kiểm tra, không tự gán là hàng trái phép |
| Độ phủ bằng chứng cho kết luận Đạt | Đầy đủ toàn bộ phạm vi và các kiểm tra bắt buộc |
| Điều kiện điểm chính | 100%, so trên giá trị chưa làm tròn |

Nếu nghiệp vụ cho phép sai lệch, tạo chính sách có phiên bản riêng để khai báo
ngưỡng, facing tối thiểu hoặc khoảng cho phép, SKU ưu tiên và ngoại lệ cụ thể.
Giao diện phải cho biết đang áp dụng chính sách nào. Một trường hoặc loại rule
chưa được hỗ trợ làm cấu hình không hợp lệ, không được âm thầm bỏ qua.

Quan hệ `orderedBefore(A, B)` cho phép hàng khác nằm giữa. Quan hệ
`adjacentTo(A, B)` yêu cầu hai block đứng liền nhau, đồng thời khai báo hướng
nếu cần. Không suy diễn mọi thứ tự trong planogram thành điều kiện đứng liền.
`expectedPosition` dạng văn bản tiếp tục là mô tả; không dùng như tọa độ.

## Chất lượng và phạm vi bằng chứng

Trước khi chấm, xác định đúng cửa hàng, khu vực kệ, planogram có hiệu lực và
phạm vi ảnh. Kiểm tra khả năng đọc nhãn, che khuất, ảnh cắt mất kệ, số tầng,
biến dạng phối cảnh và khả năng phân biệt các SKU gần giống nhau.

Số nhóm sản phẩm bằng số tầng không chứng minh ảnh đã bao phủ toàn bộ kệ.
Cần mốc cấu trúc kệ hoặc xác nhận có lưu dấu vết của người kiểm tra. Khi chỉ có
bounding box sản phẩm như pipeline hiện tại, không tự xác nhận đầy đủ phạm vi.
Tách rõ bằng chứng do máy xác minh và bằng chứng do người kiểm tra xác nhận.

Không phát hiện object không đủ để khẳng định kệ trống: kết quả là
`REVIEW_REQUIRED`, không công bố điểm hay kết luận thiếu toàn bộ sản phẩm.
Luồng hiện tại chỉ dùng `fullShelfConfirmed`; đã bỏ trường xác nhận kệ trống
không được giao diện sử dụng. Đây là chỉnh sửa nhỏ, không thay đổi luồng tạo
phiên hiện tại. Chỉ đánh dấu thiếu khi phạm vi tương ứng đã được quan sát và
bằng chứng cho phép xác định sự vắng mặt.
Ảnh mờ hoặc cắt mất một tầng dẫn đến Cần kiểm tra, không tự suy ra hết hàng.
SKU hiện diện trên ảnh cũng không chứng minh số lượng tồn kho trong cửa hàng.

Phân biệt ba loại độ phủ:

| Chỉ số | Ý nghĩa |
| --- | --- |
| Capture coverage | Phạm vi kệ yêu cầu đã quan sát và xác minh; báo VERIFIED, PARTIAL hoặc UNVERIFIED nếu chưa đo được diện tích |
| Evaluation coverage | Số kiểm tra bắt buộc có kết quả PASS hoặc FAIL trên tổng kiểm tra bắt buộc |
| Recognition coverage | Số facing nhận diện được SKU trên tổng facing phát hiện trong phạm vi |

Similarity của bộ nhận diện được lưu như similarity, không đổi thành xác suất
đúng. Các ngưỡng nhận diện phải được hiệu chỉnh trên ảnh gán nhãn đại diện cho
SKU, thiết bị, góc chụp và điều kiện sử dụng của project.

## Ghép block và kiểm tra vị trí

1. Xác định vùng kệ và tầng từ hình học, độc lập với SKU mong đợi. Không ép vị
   trí quan sát theo planogram để làm điểm tốt hơn.
2. Sắp block trái sang phải trên từng tầng. Các facing cùng SKU liền nhau tạo
   một run quan sát; chưa được coi khoảng cách pixel tùy ý là ranh giới vật lý.
3. Ghép mỗi block quan sát với tối đa một block yêu cầu. Dùng chuỗi làm mốc,
   sau đó tìm các lần xuất hiện bị chuyển tầng hoặc đổi thứ tự. Giữ tính xác
   định khi thứ tự object đầu vào thay đổi.
4. Với SKU lặp, nếu nhiều cách ghép hợp lý làm thay đổi điểm hoặc kết luận và
   ảnh không phân biệt được chúng, đánh dấu AMBIGUOUS. Không chọn cách cho điểm
   cao nhất rồi coi là chắc chắn. `A B A` quan sát `B A` có thể dùng chuỗi B A
   làm mốc; `A B A` chỉ quan sát một A cần xét sự mơ hồ giữa hai vị trí.
5. Hai block cùng SKU liền nhau chỉ gộp khi cùng quy tắc và không mất danh tính
   cần thiết; giữ các ID gốc. Nếu mang yêu cầu khác nhau nhưng không có ranh
   giới quan sát được, yêu cầu kiểm tra thủ công.
6. Thiếu hoặc dư một block không tự gây lỗi thứ tự cho toàn bộ block phía sau.
   Đánh giá các rule adjacency riêng. Không đồng nhất thứ tự tương đối với vị
   trí ô tuyệt đối, chiều rộng chiếm kệ hoặc khoảng cách vật lý.

Giai đoạn đầu tiếp tục một ảnh cho mỗi khu vực đánh giá. Nếu bổ sung nhiều ảnh,
phải chống đếm lặp cùng một facing trong phần ảnh chồng nhau trước khi cộng số.

## Công thức và mẫu số

Gọi E là tập block yêu cầu, f_i là facing yêu cầu của block i, q_i là số facing
quan sát được ghép với block đó. Các số đếm chỉ dùng sau khi khử trùng lặp và
đủ bằng chứng. Block thiếu đã xác minh có q_i bằng 0; chưa quan sát được là
UNKNOWN và không được thay bằng 0.

### Điểm tuân thủ chính

```text
c_i = min(q_i, f_i) khi block đúng SKU, đúng tầng và đúng thứ tự
c_i = 0 khi block được xác minh thiếu hoặc sai vị trí
c_i = UNKNOWN khi chưa đủ bằng chứng

Planogram compliance = 100 × Σ c_i / Σ f_i
```

Chỉ công bố điểm cho toàn phạm vi khi mọi c_i xác định được và tổng facing yêu
cầu dương. Mẫu số giữ mọi block bắt buộc, bao gồm block thiếu. Facing dư không
bù cho SKU thiếu hay vị trí khác. Không cộng hình phạt hàng dư lần nữa vào
công thức này; hàng dư tham gia các rule quyết định kết luận.

Có thể hiển thị điểm của một phần đã kiểm tra nếu ghi rõ phạm vi, nhưng không
đưa nó vào ô điểm toàn kệ hoặc trung bình của các phiên đánh giá đầy đủ.

### Chỉ số thành phần

| Chỉ số | Công thức và diễn giải |
| --- | --- |
| SKU presence | SKU bắt buộc có mặt / tổng SKU bắt buộc × 100; mỗi SKU tính một lần |
| Facing coverage | Σ min(actual_sku, expected_sku) / Σ expected_sku × 100, không xét vị trí; chỉ là chỉ số số lượng |
| Block placement | Block yêu cầu đúng SKU, tầng và thứ tự / tổng block yêu cầu × 100; block thiếu đã xác minh tính là sai |
| Facing accuracy | Block có số facing nằm trong yêu cầu của chính sách / tổng block yêu cầu × 100; kiểm tra được cả thiếu lẫn dư |
| Adjacency compliance | Rule adjacency đạt / tổng rule adjacency áp dụng × 100 |
| Unauthorized facings | Đếm facing SKU ngoài planogram và ngoài danh sách ngoại lệ trong vùng kiểm tra |
| Unknown facings | Số facing không xác định được SKU, đi kèm tổng số facing phát hiện |

Mỗi chỉ số có trạng thái AVAILABLE, PARTIAL, UNAVAILABLE hoặc NOT_APPLICABLE.
Chỉ NOT_APPLICABLE mới được loại khỏi tập rule áp dụng. UNKNOWN không phải
NOT_APPLICABLE. Không có rule adjacency thì hiển thị Không áp dụng, không tạo
điểm 100%. Chỉ công bố tỷ lệ hàng trái phép trên toàn vùng khi phân loại đầy đủ;
không dùng tỷ lệ trên phần đã nhận diện để khẳng định phần chưa nhận diện sạch.

## Kết luận nghiệp vụ và mức độ lỗi

Mỗi rule có kết quả PASS, FAIL, UNKNOWN hoặc NOT_APPLICABLE, cùng phạm vi và
bằng chứng. Mức độ CRITICAL, MAJOR, MINOR phục vụ ưu tiên xử lý; không tự đổi
điểm số. Chính sách quyết định rule nào là điều kiện bắt buộc.

| Điều kiện | Kết luận |
| --- | --- |
| Có ít nhất một rule bắt buộc đã xác minh FAIL | FAIL — Không đạt |
| Không có FAIL chắc chắn nhưng còn rule bắt buộc UNKNOWN, cấu hình sai hoặc bằng chứng chưa đủ | REVIEW_REQUIRED — Cần kiểm tra |
| Mọi rule bắt buộc PASS, bằng chứng đủ và ngưỡng điểm được thỏa mãn | PASS — Đạt |

FAIL có thể đi kèm `reviewRequired=true` khi còn vùng chưa xác minh. Một lỗi
chắc chắn không biến mất vì ảnh khác bị mờ. Điểm tổng có thể null trong phiên
FAIL vì phạm vi còn thiếu; lưu cả lý do không có điểm và lỗi đã xác minh.
Lỗi kỹ thuật, sai planogram hoặc sai khu vực không được gắn thành lỗi trưng bày.

Ở chính sách mặc định, SKU thiếu, sai tầng/thứ tự, thiếu hoặc dư facing, SKU
trái phép và adjacency bắt buộc sai đều khiến Không đạt khi đã xác minh.
SKU chưa nhận diện cần kiểm tra. Người dùng có thể thấy điểm chính 100% nhưng
Không đạt vì facing dư; giao diện phải giải thích rule gây ra kết luận đó.

## Hợp đồng dữ liệu và dấu vết kiểm tra

Đề xuất `planogram-audit-v4` để phân biệt với kết quả v3. Schema nên có các nhóm:

| Nhóm | Trường cần lưu |
| --- | --- |
| Reference | Planogram ID và version, store và zone, thời điểm chụp và nhận ảnh, snapshot đầu vào |
| Policy | Policy ID và version, cấu hình đã resolve, đơn vị FACING, loại kiểm tra vị trí, rule và ngoại lệ |
| Evidence | Ảnh gốc, ROI, object và block ID, bounding box, tầng, SKU, số facing, similarity, chất lượng và phạm vi xác minh |
| Evaluation | Phiên bản comparator và model, điểm chính, trạng thái từng metric, tử số và mẫu số, ba loại coverage |
| Decision | PASS, FAIL hoặc REVIEW_REQUIRED; reviewRequired; danh sách lý do và rule gây ra kết luận |
| Findings | Rule ID, expected và observed, mức độ, trạng thái, object liên quan, hành động sửa đề xuất |
| Review | Giá trị máy ban đầu, kết quả sau review, người sửa, thời gian, lý do và bằng chứng |

Ưu tiên `compliancePolicy` có kiểu và validation riêng trong cấu hình MongoDB,
request/response và inspection snapshot. Không dùng map KPI tùy ý làm nguồn
quy tắc chưa được kiểm tra. Backend kiểm tra nhất quán số đếm, điểm và trạng
thái callback; worker tính từ snapshot bất biến, frontend chỉ trình bày.

Chỉnh kết quả tạo một revision có dấu vết; không ghi đè bằng chứng gốc hoặc sửa
thành tích lịch sử theo policy mới. Kiểm soát quyền review bằng vai trò và phạm
vi cửa hàng hiện có. Thay đổi model, policy hay công thức phải có phiên bản.

## Giao diện và dashboard

Thẻ kết quả đầu tiên hiển thị kết luận, lý do quan trọng nhất, điểm chính và
phạm vi đánh giá. Dưới đó là tử số/mẫu số và các chỉ số thành phần. Không dùng
màu xanh chỉ vì điểm đã làm tròn thành 100.0%. Nếu chưa đủ bằng chứng, nêu hành
động cụ thể như chụp lại tầng dưới, xác nhận phạm vi hoặc kiểm tra SKU chưa rõ.

Mỗi lỗi bấm được để thấy vị trí trên ảnh, yêu cầu ban đầu, quan sát và việc cần
sửa. Không bịa ra vị trí pixel của sản phẩm thiếu nếu chưa có vùng kệ tham chiếu.

Dashboard tách ba phần:

1. Tỷ lệ Đạt, Không đạt và Cần kiểm tra trên tất cả phiên trong phạm vi báo cáo.
2. Điểm trung bình của các phiên có điểm đầy đủ, kèm số phiên có điểm và tổng
   số phiên. Phiên thiếu dữ liệu không được biến mất khỏi tỷ lệ kết luận.
3. Lỗi phổ biến, SKU ưu tiên bị thiếu, vùng thường chụp thiếu và số việc chờ sửa.

Trung bình theo phiên là Σ score / số phiên có điểm. Nếu cần điểm theo facing
thì tính 100 × Σ correctFacings / Σ expectedFacings và ghi rõ đơn vị; không gọi
hai phép tính này cùng một tên. Không trộn phiên khác phiên bản chính sách hay
khác loại metric mà không phân nhóm.

Để xem trạng thái hiện tại của hệ thống cửa hàng, dùng phiên mới nhất của từng
cửa hàng và khu vực trong kỳ. Báo cáo hoạt động và xu hướng theo lượt kiểm tra
vẫn có thể dùng tất cả phiên nhưng cần ghi rõ để việc chụp lặp không làm một cửa
hàng chi phối điểm hiện trạng. Xuất cả coverage để thấy sai lệch do loại phiên
không đánh giá được khỏi trung bình điểm.

## Các ca nghiệm thu bắt buộc

| Ca | Điểm chính | Kết luận theo mặc định |
| --- | --- | --- |
| Đúng toàn bộ SKU, vị trí và facing; phạm vi đã xác minh | 100% | Đạt |
| Yêu cầu A bốn facing, có một facing đúng vị trí | 25% | Không đạt do thiếu ba facing |
| A bốn facing và B sáu facing; A có hai đúng, B có sáu sai tầng | 20% | Không đạt |
| Yêu cầu A bốn facing, có sáu đúng vị trí | 100% | Không đạt do dư hai facing |
| Yêu cầu A B, thấy A X B, X không được phép | Có thể 100% | Không đạt do hàng trái phép |
| A B phải đứng liền nhưng X được phép nằm giữa | Có thể 100% | Không đạt do adjacency |
| Thấy SKU chưa rõ, chưa có lỗi chắc chắn | null nếu ảnh hưởng điểm | Cần kiểm tra |
| Chỉ có ảnh nửa trên kệ | null cho toàn kệ | Cần kiểm tra; không suy ra tầng dưới thiếu hàng |
| Ảnh đủ kệ đã xác minh trống và nhận diện hoạt động hợp lệ | 0% | Không đạt |
| Không có detection và chưa xác minh được kệ trống | null | Cần kiểm tra |
| Đã xác minh sai tầng ở phần trên nhưng phần dưới chưa chụp | null | Không đạt và vẫn cần kiểm tra phần dưới |
| Cấu hình số facing bằng 0 hoặc rule không hỗ trợ | null | Không cho kích hoạt cấu hình mới; phiên cũ cần kiểm tra |
| Hai cách ghép SKU lặp cho kết quả khác nhau và thiếu mốc phân biệt | null nếu ảnh hưởng điểm | Cần kiểm tra |
| Không khai báo adjacency | Không áp dụng cho chỉ số adjacency | Không ngăn Đạt |
| Hai ảnh chồng nhau chứa cùng sản phẩm | Không nhân đôi facing | Chỉ kết luận sau khi khử trùng lặp |
| Điểm thực tế 99.96% nhưng giao diện làm tròn 100.0% | Giữ giá trị gốc | Không đạt ngưỡng strict 100% |

Ngoài các ca trên, kiểm tra tính xác định của ghép block, ranh giới mẫu số,
policy snapshot không đổi khi sửa planogram, callback nhất quán, quyền review,
UI lịch sử và dashboard không trộn v3 với v4. Bộ ảnh gán nhãn phải có thiếu
facing, sai tầng, SKU gần giống, SKU lặp, crop, che khuất và ảnh không hợp lệ;
đo riêng lỗi kết luận Đạt nhầm và tỷ lệ chuyển kiểm tra thủ công.

## Thứ tự triển khai trong project

| Giai đoạn | Nội dung và điều kiện hoàn thành |
| --- | --- |
| 1 | Thêm policy có kiểu, validation trước kích hoạt, kết quả từng rule và kết luận ba trạng thái. Thiếu xác minh phạm vi thì chưa tự động Đạt. Lưu snapshot và bằng chứng review. |
| 2 | Hoàn thiện metric facing accuracy, hàng trái phép, adjacency có khai báo; xử lý tie khi ghép SKU lặp; phân biệt thiếu thật với chưa quan sát. Thêm các ca nghiệm thu tương ứng. |
| 3 | Xác minh cấu trúc và phạm vi kệ, kiểm tra ảnh mờ/crop, hiệu chỉnh nhận diện và đánh giá trên bộ ảnh thực tế. Chỉ mở tự động Đạt khi dữ liệu kiểm chứng đạt mục tiêu đã thống nhất. |
| 4 | Thêm vị trí ô tuyệt đối, share of shelf hoặc đo chiều rộng khi có tọa độ chuẩn và kích thước. Thêm giá/khuyến mãi khi có OCR và dữ liệu giá được phê duyệt. |

v1/v2/v3 tiếp tục hiển thị theo nghĩa ban đầu. Các phiên mới dùng v4 chỉ sau khi
backend, worker và frontend cùng hỗ trợ hợp đồng mới. Kết quả cũ không được tự
gắn nhãn Đạt theo chính sách mà chúng chưa từng được đánh giá.
