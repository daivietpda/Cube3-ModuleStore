#!/system/bin/sh
# Opens the settings on the TV.
if am start --user 0 -n io.github.daivietpda.hwmonitor/.SettingsActivity 2>&1 | grep -q Error; then
  echo "Hardware monitor is missing. Restart the Cube."
  echo "Không thấy Theo dõi phần cứng. Hãy khởi động lại Cube."
  exit 1
fi
echo "Settings opened on the TV."
echo "Đã mở trang cài đặt trên TV."
