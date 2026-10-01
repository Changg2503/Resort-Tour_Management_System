# Hướng dẫn xử lý Git conflict

Tài liệu này mô tả quy trình chung để xử lý conflict khi cần hợp nhất hai nhánh Git. Có thể áp dụng cho mọi nhánh feature, develop, release hoặc nhánh chính trong tương lai.

## 1. Các khái niệm sử dụng trong tài liệu

- `<target-branch>`: nhánh đích, chứa phiên bản code làm nền và sẽ nhận thay đổi cuối cùng.
- `<source-branch>`: nhánh nguồn cần được hợp nhất vào nhánh đích.
- `<conflict-fix-branch>`: nhánh trung gian dùng để xử lý conflict an toàn.

Ví dụ cách đặt tên nhánh trung gian:

```text
fix-conflict-<source>-into-<target>
```

## 2. Kiểm tra trạng thái trước khi bắt đầu

Kiểm tra nhánh hiện tại và các thay đổi chưa được lưu:

```bash
git status
```

Nếu working tree còn file đã sửa nhưng chưa commit, cần chọn một trong hai cách:

### Cách 1: Commit thay đổi đang làm

```bash
git add <file>
git commit -m "chore: save work before resolving conflicts"
```

### Cách 2: Cất tạm bằng stash

```bash
git stash push -m "temporary work before resolving conflicts"
```

Không nên bắt đầu merge khi working tree còn thay đổi chưa được lưu vì sẽ khó phân biệt code cá nhân với conflict do Git tạo ra.

## 3. Tải thông tin nhánh mới nhất từ remote

```bash
git fetch origin --prune
```

Lệnh này cập nhật danh sách remote branch mà chưa tự động merge code vào nhánh hiện tại.

Kiểm tra các nhánh remote:

```bash
git branch --remotes
```

Nếu checkout một nhánh trên GitLab nhưng Git báo không tìm thấy hoặc `invalid reference`, máy có thể chưa fetch hoặc chưa có local tracking branch. Tạo local branch theo dõi remote branch bằng:

```bash
git switch --track origin/<branch-name>
```

Nếu chỉ muốn xem hoặc chạy thử code của nhánh đó, có thể dừng tại bước này và không cần merge.

## 4. Tạo nhánh trung gian từ nhánh đích

Chuyển sang nhánh đích:

```bash
git switch <target-branch>
```

Đồng bộ nhánh đích với remote:

```bash
git pull --ff-only origin <target-branch>
```

Tạo nhánh trung gian:

```bash
git switch -c <conflict-fix-branch>
```

Nhánh trung gian lúc này chứa toàn bộ code mới nhất của nhánh đích. Mọi thao tác xử lý conflict sẽ được thực hiện trên nhánh này, không sửa trực tiếp nhánh đích.

## 5. Merge nhánh nguồn vào nhánh trung gian

```bash
git merge origin/<source-branch>
```

Nên tách riêng `git fetch` và `git merge` thay vì dùng `git pull origin <source-branch>`. Cách này giúp biết rõ nhánh nào đang được merge và dễ kiểm soát lịch sử hơn.

Nếu không có conflict, Git có thể hoàn thành merge tự động. Nếu có conflict, Git sẽ dừng lại và liệt kê các file cần xử lý.

Kiểm tra danh sách file conflict:

```bash
git status
git diff --name-only --diff-filter=U
```

## 6. Xử lý conflict trong VS Code

Mở phần Source Control hoặc Merge Editor của VS Code và xử lý từng file.

Ý nghĩa các phiên bản:

- `Current`: code đang có trên `<conflict-fix-branch>`, ban đầu được tạo từ `<target-branch>`.
- `Incoming`: code được đưa vào từ `origin/<source-branch>`.
- `Both`: giữ nội dung của cả hai phía. Sau đó thường vẫn phải chỉnh lại thủ công.

Các marker conflict trong file có dạng:

```text
< < < < < < < HEAD
Nội dung Current
= = = = = = =
Nội dung Incoming
> > > > > > > origin/<source-branch>
```

Khi xử lý cần lưu ý:

- Đọc logic của cả hai phía trước khi lựa chọn.
- Không chọn hàng loạt `Accept Current` hoặc `Accept Incoming` chỉ để hết conflict.
- Nếu cả hai phía đều cần thiết, giữ cả hai rồi chỉnh thành một phiên bản thống nhất.
- Kiểm tra import, type, API, schema database và tên biến sau khi ghép code.
- Đảm bảo không còn marker `<<<<<<<`, `=======`, `>>>>>>>`.
- Không thay đổi file không liên quan đến conflict nếu chưa xác định được lý do.

Sau khi sửa xong một file:

```bash
git add <path-to-resolved-file>
```

Có thể kiểm tra marker còn sót bằng:

```bash
git grep -n "<<<<<<<\|=======\|>>>>>>>"
```

## 7. Xác nhận đã giải quyết hết conflict

```bash
git status
git diff --check
```

Conflict đã được giải quyết về mặt Git khi không còn các trạng thái:

- `Unmerged paths`
- `both modified`
- `UU`
- `AA`
- `DU`
- `UD`

Kiểm tra lại phần đã stage:

```bash
git diff --cached
```

## 8. Build và kiểm thử

Chạy các câu lệnh phù hợp với dự án. Với repository hiện tại:

### Frontend

```bash
cd 05_Development/frontend
npm install
npm run build
```

Nếu dự án có lint hoặc test:

```bash
npm run lint
npm run test
```

### Backend

Linux hoặc macOS:

```bash
cd 05_Development/backend
./mvnw clean test
```

Windows PowerShell:

```powershell
cd 05_Development/backend
.\mvnw.cmd clean test
```

Ngoài kiểm tra tự động, cần chạy ứng dụng và kiểm tra thủ công các luồng bị ảnh hưởng. Đặc biệt chú ý khi hai nhánh cùng thay đổi route, quyền truy cập, API, entity, database hoặc component dùng chung.

## 9. Hoàn tất merge trên nhánh trung gian

Kiểm tra lần cuối:

```bash
git status
git diff --cached
```

Tạo merge commit:

```bash
git commit -m "merge: resolve conflicts between <source-branch> and <target-branch>"
```

Push nhánh trung gian lên remote:

```bash
git push -u origin <conflict-fix-branch>
```

## 10. Tạo Merge Request trên GitLab

Tạo Merge Request với:

- Source branch: `<conflict-fix-branch>`
- Target branch: `<target-branch>`

Trước khi merge cần kiểm tra:

- Tab Changes chỉ chứa thay đổi mong muốn.
- Không còn conflict trên GitLab.
- Pipeline đã chạy thành công.
- Build và test local đã đạt yêu cầu.
- Không vô tình đưa file môi trường, secret hoặc thay đổi cá nhân vào commit.
- Reviewer đã kiểm tra các đoạn code được chọn thủ công khi xử lý conflict.

Sau khi đạt yêu cầu, thực hiện merge trên GitLab.

## 11. Hủy quá trình merge khi chưa commit

Nếu đang xử lý conflict nhưng muốn quay về trạng thái trước khi chạy `git merge`:

```bash
git merge --abort
```

Lệnh này chỉ dùng khi merge chưa được commit. Các thay đổi xử lý conflict chưa commit sẽ bị bỏ.

Không dùng `git reset --hard` để hủy merge nếu chưa hiểu rõ hậu quả vì lệnh này có thể làm mất thay đổi cá nhân.

## 12. Khôi phục thay đổi từ stash

Nếu đã stash ở bước chuẩn bị, chỉ khôi phục sau khi merge hoàn tất và working tree sạch:

```bash
git stash list
git stash pop
```

`stash pop` cũng có thể tạo conflict nếu phần code cất tạm thay đổi cùng vị trí với code vừa merge. Khi đó xử lý tương tự như conflict thông thường rồi stage lại file.

## Tóm tắt quy trình

```text
origin/<target-branch>
          │
          └── tạo <conflict-fix-branch>
                       │
                       ├── merge origin/<source-branch>
                       ├── xử lý từng conflict trong VS Code
                       ├── kiểm tra marker và Git status
                       ├── build, test và chạy thử
                       ├── commit và push
                       └── Merge Request vào <target-branch>
```

Nguyên tắc quan trọng nhất: xử lý conflict trên nhánh trung gian, đọc logic của cả hai phía, kiểm thử trước khi push và chỉ merge vào nhánh đích qua Merge Request đã được review.
