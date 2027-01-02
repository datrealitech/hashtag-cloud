<p align="center"><img src=".github/assets/banner.png" alt="Hash Cloud: chia sẻ tệp bằng hashtag"></p>

<p align="center">
  <a href="README.md">English</a> · <b>Tiếng Việt</b> · <a href="https://datrealitech.github.io/hashtag-cloud/">Trang web</a> · <a href="DEVELOPMENT.md">Hướng dẫn phát triển</a>
</p>

<div align="center">

[![Android CI](https://github.com/datrealitech/hashtag-cloud/actions/workflows/android.yml/badge.svg)](https://github.com/datrealitech/hashtag-cloud/actions/workflows/android.yml)
[![Stars](https://img.shields.io/github/stars/datrealitech/hashtag-cloud?style=flat&logo=github&color=FFC93C&labelColor=1B1A3A)](https://github.com/datrealitech/hashtag-cloud/stargazers)
[![Last commit](https://img.shields.io/github/last-commit/datrealitech/hashtag-cloud?color=19B98A&labelColor=1B1A3A)](https://github.com/datrealitech/hashtag-cloud/commits)
[![License: MIT](https://img.shields.io/badge/License-MIT-FFC93C?labelColor=1B1A3A)](LICENSE)
![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B-2F3BD6?logo=android&logoColor=white&labelColor=1B1A3A)
![Kotlin](https://img.shields.io/badge/Kotlin-2.0-9147FF?logo=kotlin&logoColor=white&labelColor=1B1A3A)
![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-2F3BD6?logo=jetpackcompose&logoColor=white&labelColor=1B1A3A)
![Supabase](https://img.shields.io/badge/Supabase-Postgres%20%2B%20Storage-19B98A?logo=supabase&logoColor=white&labelColor=1B1A3A)

</div>

<div align="center">

[![Tải cho Android](https://img.shields.io/badge/T%E1%BA%A3i%20v%E1%BB%81-APK%201.0.0-2F3BD6?style=for-the-badge&logo=android&logoColor=white&labelColor=1B1A3A)](https://datrealitech.github.io/hashtag-cloud/hashcloud-1.0.0.apk)

</div>

**Hash Cloud** là ứng dụng Android chia sẻ tệp bằng hashtag. Tạo `#dalat_2026`, thả ảnh và tài liệu vào, ai tham gia hashtag cũng nhận được. Không cần quản lý thư mục, không cần xin email từng người.

## Ảnh chụp màn hình

<table>
  <tr>
    <td align="center" width="25%"><img src=".github/assets/login.png" alt="Đăng nhập"><br><sub><b>Đăng nhập</b></sub></td>
    <td align="center" width="25%"><img src=".github/assets/home.png" alt="Hashtag của bạn"><br><sub><b>Hashtag của bạn</b></sub></td>
    <td align="center" width="25%"><img src=".github/assets/hashtag.png" alt="Tệp trong hashtag"><br><sub><b>Tệp trong hashtag</b></sub></td>
    <td align="center" width="25%"><img src=".github/assets/preview.png" alt="Xem trước trong app"><br><sub><b>Xem trước trong app</b></sub></td>
  </tr>
  <tr>
    <td align="center" width="25%"><img src=".github/assets/members.png" alt="Thành viên"><br><sub><b>Thành viên</b></sub></td>
    <td align="center" width="25%"><img src=".github/assets/qr.png" alt="Mời bằng mã QR"><br><sub><b>Mời bằng mã QR</b></sub></td>
    <td align="center" width="25%"><img src=".github/assets/join.png" alt="Tham gia"><br><sub><b>Tham gia</b></sub></td>
    <td align="center" width="25%"><img src=".github/assets/profile.png" alt="Hồ sơ"><br><sub><b>Hồ sơ</b></sub></td>
  </tr>
</table>

<sub>Chụp từ ứng dụng chạy trên máy ảo Android, với dữ liệu mẫu.</sub>

## Tính năng

| | |
|---|---|
| **Hashtag là không gian chung** | Tạo mới, hoặc tham gia bằng tên, link mời hay mã QR. |
| **Mật khẩu tham gia** | Khóa hashtag bằng mật khẩu; nhập sai nhiều lần sẽ bị máy chủ chặn. |
| **Mọi loại tệp** | Tối đa 50 MB mỗi tệp và 1 GB mỗi tài khoản. |
| **Xem ngay trong app** | Ảnh (có phóng to), PDF, video, âm thanh và văn bản. |
| **Tìm tệp nhanh** | Gõ không dấu vẫn ra ("cau dat" tìm được "Cầu Đất"), lọc theo loại, sắp xếp. |
| **Nhận tệp từ app khác** | Gửi thẳng từ thư viện ảnh hay app chat vào hashtag. |
| **Thông báo tệp mới** | App tự kiểm tra trong nền khoảng 15 phút một lần. |
| **Kho cá nhân** | Chỗ riêng chỉ mình bạn thấy. |
| **Công cụ an toàn** | Báo cáo tệp, chặn người, xóa thành viên, xóa tài khoản cùng mọi tệp của mình. |
| **Tiếng Việt và tiếng Anh** | Tự theo ngôn ngữ của máy. |

## Cài đặt

Tải [`hashcloud-1.0.0.apk`](https://datrealitech.github.io/hashtag-cloud/hashcloud-1.0.0.apk) trên điện thoại Android 8.0 trở lên, mở tệp và cho phép cài từ nguồn này nếu được hỏi.

<sub>SHA-256: `a0f2de4132ea2b4de17de8f21a3d8b421b15f42c2a48952585c6f0ca6567797b`</sub>

## Tự build từ mã nguồn

Cần JDK 17 trở lên và Android SDK (platform 36).

```bash
git clone https://github.com/datrealitech/hashtag-cloud.git
cd hashtag-cloud
./gradlew :app:assembleDebug
adb install app/build/outputs/apk/debug/app-debug.apk
```

Mỗi lần đẩy code, [GitHub Actions](https://github.com/datrealitech/hashtag-cloud/actions/workflows/android.yml) cũng tự build và đính kèm APK thử nghiệm. Cách nối máy chủ riêng và bật đăng nhập Google nằm trong [hướng dẫn phát triển](DEVELOPMENT.md) (tiếng Anh).

## Ủng hộ dự án

Nếu thấy Hash Cloud hữu ích, bạn tặng một sao để nhiều người biết tới hơn nhé.

<a href="https://star-history.com/#datrealitech/hashtag-cloud&Date">
  <img src="https://api.star-history.com/svg?repos=datrealitech/hashtag-cloud&type=Date" alt="Star history chart" width="640">
</a>

## Liên hệ

Phát triển bởi REALITECH COMPANY LIMITED · [dat@realitech.dev](mailto:dat@realitech.dev) · [Điều khoản](https://datrealitech.github.io/hashtag-cloud/terms.html) · [Quyền riêng tư](https://datrealitech.github.io/hashtag-cloud/privacy.html)

## Giấy phép

Phát hành theo [giấy phép MIT](LICENSE). Phông chữ Be Vietnam Pro đi kèm dùng [SIL Open Font License](licenses/BeVietnamPro-OFL.txt).
