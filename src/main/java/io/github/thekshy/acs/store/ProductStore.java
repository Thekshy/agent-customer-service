package io.github.thekshy.acs.store;

import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 商品目录（内存 seed）：售前导购 agent 的数据源。
 */
@Component
public class ProductStore {

    /**
     * @param id          商品 ID
     * @param name        商品名
     * @param category    类目
     * @param priceYuan   售价（元）
     * @param stock       库存
     * @param specs       规格参数
     * @param description 卖点描述
     */
    public record Product(String id, String name, String category,
                          double priceYuan, int stock,
                          Map<String, String> specs, String description) {
    }

    private final List<Product> products = List.of(
            new Product("P1001", "极地男士羽绒服 90白鸭绒", "服装", 899.0, 42,
                    Map.of("充绒量", "200g", "蓬松度", "800", "适用温度", "-25℃~5℃", "版型", "常规"),
                    "90%白鸭绒填充，800蓬松度，防泼水面料，极寒地区通勤首选。"),
            new Product("P1002", "轻量女士跑步风衣", "服装", 299.0, 156,
                    Map.of("重量", "180g", "防风等级", "5级", "透气孔", "腋下双排", "版型", "修身"),
                    "超轻便携可收纳，反光条夜跑安全设计，5级防风。"),
            new Product("P1003", "主动降噪无线耳机 Pro", "数码", 1299.0, 88,
                    Map.of("降噪深度", "45dB", "续航", "36小时(含仓)", "蓝牙", "5.4", "防水", "IPX5"),
                    "45dB深度降噪，LDAC高清音质，36小时超长续航，双设备同时连接。"),
            new Product("P1004", "智能手表运动版 46mm", "数码", 1499.0, 35,
                    Map.of("屏幕", "1.43英寸 AMOLED", "续航", "14天", "防水", "5ATM", "定位", "双频GPS"),
                    "双频GPS精准轨迹，100+运动模式，血氧心率睡眠全监测，14天续航。"),
            new Product("P1005", "电竞机械键盘 87键", "数码", 499.0, 210,
                    Map.of("轴体", "红轴(线性)", "连接", "三模(蓝牙/2.4G/有线)", "背光", "RGB", "键帽", "PBT"),
                    "全键无冲，三模连接，PBT键帽不打油，热插拔轴座。"),
            new Product("P1006", "真空保温杯 500ml", "家居", 129.0, 480,
                    Map.of("保温", "12小时", "材质", "316不锈钢", "重量", "280g", "口径", "5cm"),
                    "316医用级不锈钢，12小时保温保冷，一键开合弹盖。"),
            new Product("P1007", "乳胶弹簧床垫 1.8m", "家居", 3299.0, 12,
                    Map.of("厚度", "25cm", "软硬", "适中偏硬", "弹簧", "独立袋装×820", "保修", "10年"),
                    "泰国进口乳胶层+独立袋装弹簧，静音抗干扰，10年质保。")
    );

    public Optional<Product> byId(String id) {
        return products.stream().filter(p -> p.id().equalsIgnoreCase(id == null ? "" : id)).findFirst();
    }

    /** 按名称/类目关键词模糊匹配 */
    public List<Product> search(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return List.of();
        }
        String lower = keyword.toLowerCase();
        return products.stream()
                .filter(p -> p.name().toLowerCase().contains(lower)
                        || p.category().contains(keyword)
                        || p.description().contains(keyword))
                .toList();
    }

    public List<Product> all() {
        return products;
    }
}
