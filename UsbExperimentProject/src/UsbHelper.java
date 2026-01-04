import java.io.*;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;

public class UsbHelper {

    public String getCurrentUser() {
        return System.getProperty("user.name");
    }

    /**
     * 【关键修改】使用 PowerShell 代替 WMIC
     * 解决 "CreateProcess error=2" 和 Windows 11 兼容性问题
     */
    public List<UsbDeviceInfo> scanUsbHardware() {
        List<UsbDeviceInfo> list = new ArrayList<>();

        // PowerShell 脚本：筛选 ID 包含 USB 的设备，并输出为 CSV
        String psCommand = "Get-PnpDevice -PresentOnly | Where-Object { $_.InstanceId -like '*USB*' } | Select-Object FriendlyName, InstanceId, Manufacturer, Status | ConvertTo-Csv -NoTypeInformation";

        List<String> commands = new ArrayList<>();
        commands.add("powershell.exe");
        commands.add("-Command");
        commands.add(psCommand);

        try {
            ProcessBuilder pb = new ProcessBuilder(commands);
            Process p = pb.start();

            // 【重点】处理中文编码问题
            // Windows 中文版 PowerShell 输出通常是 GBK (Charset.defaultCharset() 通常能识别)
            // 如果仍然乱码，可以将下方参数改为 Charset.forName("GBK")
            BufferedReader reader = new BufferedReader(new InputStreamReader(p.getInputStream(), Charset.forName("GBK")));

            String line;
            boolean isHeader = true;

            while ((line = reader.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty()) continue;

                // 跳过 CSV 表头
                if (isHeader) {
                    isHeader = false;
                    continue;
                }

                // PowerShell CSV 格式通常是: "Name","ID","Mfg","Status"
                // 我们使用 split 分割，且只分割出前4项，防止名称中有逗号导致错乱
                // 正则说明：按 "," 分割（处理带引号的CSV）
                String[] parts = line.split("\",\"");

                if (parts.length >= 3) {
                    // 清理首尾的引号
                    String name = clean(parts[0]);
                    String id   = clean(parts[1]);
                    String mfg  = clean(parts[2]);
                    String status = parts.length > 3 ? clean(parts[3]) : "OK";

                    list.add(new UsbDeviceInfo(name, id, mfg, status));
                }
            }
            reader.close();

        } catch (IOException e) {
            System.err.println("执行 PowerShell 失败: " + e.getMessage());
            // 如果连 powershell 都找不到，添加一个假数据提示用户
            list.add(new UsbDeviceInfo("检测失败", "Error", "请检查PowerShell环境", "Fail"));
        }
        return list;
    }

    // 辅助方法：去除引号
    private String clean(String str) {
        return str.replace("\"", "");
    }

    // --- 以下代码与之前相同，用于文件操作 ---

    public List<File> getDrives() {
        List<File> driveList = new ArrayList<>();
        File[] roots = File.listRoots();
        if (roots != null) {
            for (File root : roots) {
                if (root.exists()) {
                    driveList.add(root);
                }
            }
        }
        return driveList;
    }

    public void writeText(File file, String text) throws IOException {
        try (FileWriter fw = new FileWriter(file)) {
            fw.write(text);
        }
    }

    public String copyFileWithSpeed(File source, File target) throws IOException {
        long start = System.currentTimeMillis();
        Files.copy(source.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING);
        long end = System.currentTimeMillis();

        long timeMs = end - start;
        long size = source.length();

        if (timeMs == 0) timeMs = 1;
        double speed = (size / 1024.0 / 1024.0) / (timeMs / 1000.0);

        return String.format("%.2f MB/s", speed);
    }
}