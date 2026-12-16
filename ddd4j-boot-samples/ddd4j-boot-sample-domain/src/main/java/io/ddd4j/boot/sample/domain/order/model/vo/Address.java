package io.ddd4j.boot.sample.domain.order.model.vo;

import com.fasterxml.jackson.annotation.JsonProperty;

import com.fasterxml.jackson.annotation.JsonCreator;

import java.util.Objects;

/**
 * 地址值对象
 *
 * <p>领域语义：以不可变对象 表达收货地址，省份与城市必填、
 * 区县与详细地址可缺省；地址只作为值参与比较，不承载身份标识。</p>
 */
public final class Address {

    private static final long serialVersionUID = 0L;

    private final String province;

    private final String city;

    private final String district;

    private final String detail;

    private final String zipCode;

    /**
     * 创建收货地址并校验省份与城市。
     *
     * @param province 省份，不能为空或纯空白
     * @param city 城市，不能为空或纯空白
     * @param district 区县，可为 {@code null}
     * @param detail 街道和门牌号等详细地址，可为 {@code null}
     * @param zipCode 邮政编码，可为 {@code null}
     * @throws IllegalArgumentException 省份或城市为空、纯空白时抛出
     */
    @JsonCreator()
    public Address(@JsonProperty("province") String province, @JsonProperty("city") String city, @JsonProperty("district") String district, @JsonProperty("detail") String detail, @JsonProperty("zipCode") String zipCode) {
        if (province == null || province.trim().isEmpty()) {
            throw new IllegalArgumentException("省份不能为空");
        }
        if (city == null || city.trim().isEmpty()) {
            throw new IllegalArgumentException("城市不能为空");
        }
        this.province = province;
        this.city = city;
        this.district = district;
        this.detail = detail;
        this.zipCode = zipCode;
    }

    /**
     * 拼接省市区与详细地址，得到完整地址文本。
     *
     * <p>区县与详细地址为 {@code null} 时按空串处理，缺失层级不会产生「null」字样。</p>
     *
     * @return 省 + 市 + 区 + 详细地址拼接而成的完整地址
     */
    public String getFullAddress() {
        return String.format("%s%s%s%s", province, city, district != null ? district : "", detail != null ? detail : "");
    }

    /**
     * 读取省份。
     *
     * @return 省份
     */
    @JsonProperty("province")
    public String province() {
        return province;
    }

    /**
     * 读取城市。
     *
     * @return 城市
     */
    @JsonProperty("city")
    public String city() {
        return city;
    }

    /**
     * 读取区县。
     *
     * @return 区县，未填写时为 {@code null}
     */
    @JsonProperty("district")
    public String district() {
        return district;
    }

    /**
     * 读取详细地址。
     *
     * @return 详细地址，未填写时为 {@code null}
     */
    @JsonProperty("detail")
    public String detail() {
        return detail;
    }

    /**
     * 读取邮政编码。
     *
     * @return 邮政编码，未填写时为 {@code null}
     */
    @JsonProperty("zipCode")
    public String zipCode() {
        return zipCode;
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (Objects.isNull(obj) || getClass() != obj.getClass()) {
            return false;
        }
        Address other = (Address) obj;
        return Objects.equals(this.province, other.province) && Objects.equals(this.city, other.city) && Objects.equals(this.district, other.district) && Objects.equals(this.detail, other.detail) && Objects.equals(this.zipCode, other.zipCode);
    }

    @Override
    public int hashCode() {
        int result = 0;
        result = 31 * result + Objects.hashCode(province);
        result = 31 * result + Objects.hashCode(city);
        result = 31 * result + Objects.hashCode(district);
        result = 31 * result + Objects.hashCode(detail);
        result = 31 * result + Objects.hashCode(zipCode);
        return result;
    }

    @Override
    public String toString() {
        return "Address[province=" + province + ", city=" + city + ", district=" + district + ", detail=" + detail + ", zipCode=" + zipCode + "]";
    }
}
