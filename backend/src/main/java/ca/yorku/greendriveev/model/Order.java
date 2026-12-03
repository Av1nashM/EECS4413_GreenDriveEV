package ca.yorku.greendriveev.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * A placed order (PB18-PB20). Only the card brand and last four digits are kept;
 * the full card number, expiry and CVV are validated and then discarded.
 */
@Entity
@Table(name = "orders")
public class Order {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false,
        foreignKey = @ForeignKey(name = "fk_orders_user"))
    private User user;

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<OrderItem> items = new ArrayList<>();

    @Column(nullable = false, length = 20)
    private String status = "PAID";

    // Money
    @Column(nullable = false) private double subtotal;
    @Column(name = "tax_rate", nullable = false) private double taxRate;
    @Column(nullable = false) private double tax;
    @Column(nullable = false) private double total;

    // PB19: shipping information
    @Column(name = "ship_full_name", nullable = false, length = 100) private String shipFullName;
    @Column(name = "ship_phone", nullable = false, length = 30) private String shipPhone;
    @Column(name = "ship_address1", nullable = false, length = 150) private String shipAddress1;
    @Column(name = "ship_address2", length = 150) private String shipAddress2;
    @Column(name = "ship_city", nullable = false, length = 80) private String shipCity;
    @Column(name = "ship_province", nullable = false, length = 2) private String shipProvince;
    @Column(name = "ship_postal_code", nullable = false, length = 7) private String shipPostalCode;
    @Column(name = "ship_country", nullable = false, length = 40) private String shipCountry;

    // PB18: payment summary (never the full card number or CVV)
    @Column(name = "card_brand", nullable = false, length = 20) private String cardBrand;
    @Column(name = "card_last4", nullable = false, length = 4) private String cardLast4;
    @Column(name = "cardholder_name", nullable = false, length = 100) private String cardholderName;

    @Column(name = "contact_email", length = 255) private String contactEmail;

    // UC P3: billing address (a copy of the shipping address when the customer said they are the same)
    @Embedded
    @AttributeOverrides({
        @AttributeOverride(name = "fullName", column = @Column(name = "bill_full_name", length = 100)),
        @AttributeOverride(name = "phone", column = @Column(name = "bill_phone", length = 30)),
        @AttributeOverride(name = "address1", column = @Column(name = "bill_address1", length = 150)),
        @AttributeOverride(name = "address2", column = @Column(name = "bill_address2", length = 150)),
        @AttributeOverride(name = "city", column = @Column(name = "bill_city", length = 80)),
        @AttributeOverride(name = "province", column = @Column(name = "bill_province", length = 2)),
        @AttributeOverride(name = "postalCode", column = @Column(name = "bill_postal_code", length = 7)),
        @AttributeOverride(name = "country", column = @Column(name = "bill_country", length = 40))
    })
    private Address billing;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() { createdAt = LocalDateTime.now(); }

    public Order() {}

    public Long getId() { return id; }
    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }
    public List<OrderItem> getItems() { return items; }
    public void addItem(OrderItem item) { item.setOrder(this); items.add(item); }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public double getSubtotal() { return subtotal; }
    public void setSubtotal(double subtotal) { this.subtotal = subtotal; }
    public double getTaxRate() { return taxRate; }
    public void setTaxRate(double taxRate) { this.taxRate = taxRate; }
    public double getTax() { return tax; }
    public void setTax(double tax) { this.tax = tax; }
    public double getTotal() { return total; }
    public void setTotal(double total) { this.total = total; }
    public String getShipFullName() { return shipFullName; }
    public void setShipFullName(String v) { this.shipFullName = v; }
    public String getShipPhone() { return shipPhone; }
    public void setShipPhone(String v) { this.shipPhone = v; }
    public String getShipAddress1() { return shipAddress1; }
    public void setShipAddress1(String v) { this.shipAddress1 = v; }
    public String getShipAddress2() { return shipAddress2; }
    public void setShipAddress2(String v) { this.shipAddress2 = v; }
    public String getShipCity() { return shipCity; }
    public void setShipCity(String v) { this.shipCity = v; }
    public String getShipProvince() { return shipProvince; }
    public void setShipProvince(String v) { this.shipProvince = v; }
    public String getShipPostalCode() { return shipPostalCode; }
    public void setShipPostalCode(String v) { this.shipPostalCode = v; }
    public String getShipCountry() { return shipCountry; }
    public void setShipCountry(String v) { this.shipCountry = v; }
    public String getCardBrand() { return cardBrand; }
    public void setCardBrand(String v) { this.cardBrand = v; }
    public String getCardLast4() { return cardLast4; }
    public void setCardLast4(String v) { this.cardLast4 = v; }
    public String getCardholderName() { return cardholderName; }
    public void setCardholderName(String v) { this.cardholderName = v; }
    public Address getBilling() { return billing; }
    public void setBilling(Address billing) { this.billing = billing; }
    public String getContactEmail() { return contactEmail; }
    public void setContactEmail(String contactEmail) { this.contactEmail = contactEmail; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
