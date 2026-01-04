import javax.swing.SwingUtilities;
import javax.swing.UIManager;

public class Main {
    public static void main(String[] args) {
        // 设置外观为 Windows 风格
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) {}

        // 启动界面
        SwingUtilities.invokeLater(() -> {
            new AppWindow().setVisible(true);
        });
    }
}