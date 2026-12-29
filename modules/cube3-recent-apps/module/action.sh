#!/system/bin/sh
# Opens the window with its settings on the TV.
if am start --user 0 -n io.github.daivietpda.recentapps/.RecentsActivity --ez settings true 2>&1 | grep -q Error; then
  echo "Recent apps is missing. Restart the Cube."
  echo "Không thấy App gần đây. Hãy khởi động lại Cube."
  exit 1
fi
echo "Settings opened on the TV."
echo "Đã mở trang cài đặt trên TV."
