package ca.yorku.greendriveev.model;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/** A postal address. Embedded in {@link AccountProfile} (defaults) and {@link Order} (billing). */
@Embeddable
public class Address {

    @Column(length = 100) private String fullName;
    @Column(length = 30) private String phone;
    @Column(length = 150) private String address1;
    @Column(length = 150) private String address2;
    @Column(length = 80) private String city;
    @Column(length = 2) private String province;
    @Column(length = 7) private String postalCode;
    @Column(length = 40) private String country;

    public Address() {}

    public Address(String fullName, String phone, String address1, String address2,
                   String city, String province, String postalCode, String country) {
        this.fullName = fullName;
        this.phone = phone;
        this.address1 = address1;
        this.address2 = address2;
        this.city = city;
        this.province = province;
        this.postalCode = postalCode;
        this.country = country;
    }

    public String getFullName() { return fullName; }
    public String getPhone() { return phone; }
    public String getAddress1() { return address1; }
    public String getAddress2() { return address2; }
    public String getCity() { return city; }
    public String getProvince() { return province; }
    public String getPostalCode() { return postalCode; }
    public String getCountry() { return country; }
}
