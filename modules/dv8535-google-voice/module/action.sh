#!/system/bin/sh
# Opens the settings app on the TV.
sh "${0%/*}/unblock.sh"
if am start --user 0 -n io.github.daivietpda.voicesearch/.SettingsActivity 2>&1 | grep -q Error; then
  echo "The settings app is missing. Restart the box."
  echo "Không thấy app cài đặt. Hãy khởi động lại box."
  exit 1
fi
echo "Settings opened on the TV."
echo "Đã mở trang cài đặt trên TV."
