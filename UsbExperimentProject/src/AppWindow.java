import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import javax.swing.filechooser.FileSystemView;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.io.File;
import java.util.List;

public class AppWindow extends JFrame {
    private UsbHelper helper = new UsbHelper();

    // UI 组件
    private JTable hwTable;
    private JTextArea logArea;
    private JComboBox<File> driveBox;
    private JTextArea fileListArea;

    // 状态记录，用于对比实现热插拔检测
    private List<File> lastDrives;
    private Timer monitorTimer;

    public AppWindow() {
        setTitle("USB 接口技术实验 (Java版)");
        setSize(950, 650);
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setLocationRelativeTo(null);

        initUI();

        // 初始化数据
        lastDrives = helper.getDrives();
        refreshDriveBox();
        refreshHardware();

        // 启动热插拔监控定时器 (每2秒检查一次)
        monitorTimer = new Timer(2000, e -> checkHotPlug());
        monitorTimer.start();
    }

    private void initUI() {
        Container cp = getContentPane();
        cp.setLayout(new BorderLayout(5, 5));

        // 1. 顶部：显示当前用户
        JPanel topPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        JLabel userLbl = new JLabel("当前登录用户: " + helper.getCurrentUser());
        userLbl.setFont(new Font("宋体", Font.BOLD, 14));
        userLbl.setForeground(new Color(0, 102, 204));
        topPanel.add(userLbl);
        cp.add(topPanel, BorderLayout.NORTH);

        // 2. 中间：分割面板（左边硬件表，右边文件操作）
        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT);
        split.setDividerLocation(480);

        // 左面板：硬件信息
        JPanel leftPanel = new JPanel(new BorderLayout());
        leftPanel.setBorder(BorderFactory.createTitledBorder("USB 总线设备列表 (WMI)"));
        String[] cols = {"设备名称", "制造商", "设备ID", "状态"};
        DefaultTableModel model = new DefaultTableModel(cols, 0);
        hwTable = new JTable(model);
        leftPanel.add(new JScrollPane(hwTable), BorderLayout.CENTER);
        JButton btnRefreshHw = new JButton("手动刷新硬件列表");
        btnRefreshHw.addActionListener(e -> refreshHardware());
        leftPanel.add(btnRefreshHw, BorderLayout.SOUTH);

        // 右面板：文件操作
        JPanel rightPanel = new JPanel(new BorderLayout());
        rightPanel.setBorder(BorderFactory.createTitledBorder("U盘文件操作与测试"));

        // 选盘符区域
        JPanel drivePanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        drivePanel.add(new JLabel("请选择U盘盘符: "));
        driveBox = new JComboBox<>();
        driveBox.addActionListener(e -> showFiles()); // 选盘符后自动刷新文件列表
        drivePanel.add(driveBox);
        rightPanel.add(drivePanel, BorderLayout.NORTH);

        // 文件显示区
        fileListArea = new JTextArea();
        fileListArea.setEditable(false);
        rightPanel.add(new JScrollPane(fileListArea), BorderLayout.CENTER);

        // 按钮区
        JPanel btnPanel = new JPanel(new GridLayout(2, 2, 5, 5));
        JButton btnWrite = new JButton("写入测试文本");
        JButton btnCopy = new JButton("拷入文件到U盘");
        JButton btnDel = new JButton("删除测试文件");
        JButton btnSpace = new JButton("查看容量");

        btnWrite.addActionListener(this::actionWrite);
        btnCopy.addActionListener(this::actionCopy);
        btnDel.addActionListener(this::actionDelete);
        btnSpace.addActionListener(this::actionSpace);

        btnPanel.add(btnWrite);
        btnPanel.add(btnCopy);
        btnPanel.add(btnDel);
        btnPanel.add(btnSpace);
        rightPanel.add(btnPanel, BorderLayout.SOUTH);

        split.setLeftComponent(leftPanel);
        split.setRightComponent(rightPanel);
        cp.add(split, BorderLayout.CENTER);

        // 3. 底部：日志
        logArea = new JTextArea(5, 20);
        logArea.setEditable(false);
        JScrollPane logScroll = new JScrollPane(logArea);
        logScroll.setBorder(BorderFactory.createTitledBorder("系统日志 / 热插拔监控"));
        cp.add(logScroll, BorderLayout.SOUTH);
    }

    // --- 核心逻辑方法 ---

    // 检查热插拔
    private void checkHotPlug() {
        List<File> currentDrives = helper.getDrives();

        // 简单通过数量变化来判断（实际可做更复杂的差集对比）
        if (currentDrives.size() > lastDrives.size()) {
            log("检测到新设备插入！正在刷新信息...");
            refreshHardware();
        } else if (currentDrives.size() < lastDrives.size()) {
            log("检测到设备拔出！");
            refreshHardware();
            fileListArea.setText("");
        }

        // 如果盘符变化，更新下拉框
        if (currentDrives.size() != lastDrives.size()) {
            lastDrives = currentDrives;
            refreshDriveBox();
        }
    }

    private void refreshHardware() {
        DefaultTableModel model = (DefaultTableModel) hwTable.getModel();
        model.setRowCount(0);
        List<UsbDeviceInfo> list = helper.scanUsbHardware();
        for (UsbDeviceInfo info : list) {
            model.addRow(new Object[]{info.getName(), info.getManufacturer(), info.getDeviceId(), info.getStatus()});
        }
        log("硬件列表已更新，发现 " + list.size() + " 个相关项。");
    }

    private void refreshDriveBox() {
        driveBox.removeAllItems();
        FileSystemView fsv = FileSystemView.getFileSystemView();
        for (File f : lastDrives) {
            driveBox.addItem(f); // 这里会调用File.toString()显示盘符路径
        }
    }

    private void showFiles() {
        File drive = (File) driveBox.getSelectedItem();
        if (drive == null) return;

        StringBuilder sb = new StringBuilder();
        sb.append("当前盘符: ").append(drive.getAbsolutePath()).append("\n");
        sb.append("--------------------------------\n");

        File[] files = drive.listFiles();
        if (files != null) {
            for (File f : files) {
                String tag = f.isDirectory() ? "[目录]" : "[文件]";
                if (f.isHidden()) tag += "(隐藏)";
                sb.append(String.format("%-10s %s (%d KB)\n", tag, f.getName(), f.length()/1024));
            }
        }
        fileListArea.setText(sb.toString());
        fileListArea.setCaretPosition(0);
    }

    // --- 按钮事件 ---

    private void actionWrite(ActionEvent e) {
        File drive = (File) driveBox.getSelectedItem();
        if (drive == null) return;

        String input = JOptionPane.showInputDialog(this, "请输入要写入的内容:");
        if (input != null && !input.isEmpty()) {
            File target = new File(drive, "test_usb.txt");
            try {
                helper.writeText(target, input);
                log("写入成功: " + target.getAbsolutePath());
                showFiles();
            } catch (Exception ex) {
                log("写入失败: " + ex.getMessage());
            }
        }
    }

    private void actionCopy(ActionEvent e) {
        File drive = (File) driveBox.getSelectedItem();
        if (drive == null) return;

        JFileChooser fc = new JFileChooser();
        if (fc.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            File source = fc.getSelectedFile();
            File dest = new File(drive, source.getName());

            log("开始拷贝: " + source.getName() + " -> U盘...");

            // 开线程拷贝防止界面卡死
            new Thread(() -> {
                try {
                    String speed = helper.copyFileWithSpeed(source, dest);
                    SwingUtilities.invokeLater(() -> {
                        log("拷贝完成！传输速率: " + speed);
                        showFiles();
                    });
                } catch (Exception ex) {
                    SwingUtilities.invokeLater(() -> log("拷贝出错: " + ex.getMessage()));
                }
            }).start();
        }
    }

    private void actionDelete(ActionEvent e) {
        File drive = (File) driveBox.getSelectedItem();
        if (drive == null) return;

        String name = JOptionPane.showInputDialog(this, "输入要删除的文件名:", "test_usb.txt");
        if (name != null) {
            File target = new File(drive, name);
            if (target.exists()) {
                if (target.delete()) {
                    log("文件已删除: " + name);
                    showFiles();
                } else {
                    log("删除失败，可能文件被占用。");
                }
            } else {
                log("文件不存在。");
            }
        }
    }

    private void actionSpace(ActionEvent e) {
        File drive = (File) driveBox.getSelectedItem();
        if (drive == null) return;
        long total = drive.getTotalSpace();
        long free = drive.getFreeSpace();
        String msg = String.format("总容量: %.2f GB\n剩余: %.2f GB",
                total/1024.0/1024.0/1024.0, free/1024.0/1024.0/1024.0);
        JOptionPane.showMessageDialog(this, msg);
    }

    private void log(String msg) {
        logArea.append(msg + "\n");
        // 滚动到底部
        logArea.setCaretPosition(logArea.getDocument().getLength());
    }
}