// 没有任何 package 声明，直接放在 src 下

public class UsbDeviceInfo {
    private String name;        // 设备名称
    private String deviceId;    // 设备ID
    private String manufacturer; // 制造商
    private String status;      // 状态

    public UsbDeviceInfo(String name, String deviceId, String manufacturer, String status) {
        this.name = name;
        this.deviceId = deviceId;
        this.manufacturer = manufacturer;
        this.status = status;
    }

    public String getName() { return name; }
    public String getDeviceId() { return deviceId; }
    public String getManufacturer() { return manufacturer; }
    public String getStatus() { return status; }
}