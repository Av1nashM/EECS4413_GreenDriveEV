package ca.yorku.greendriveev.model;

import jakarta.persistence.*;

/** UC P2: the default shipping and billing information saved with a new account. */
@Entity
@Table(name = "account_profiles", uniqueConstraints = {
    @UniqueConstraint(name = "uk_account_profiles_user", columnNames = "user_id")
})
public class AccountProfile {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false,
        foreignKey = @ForeignKey(name = "fk_account_profiles_user"))
    private User user;

    @Embedded
    @AttributeOverrides({
        @AttributeOverride(name = "fullName", column = @Column(name = "ship_full_name", length = 100)),
        @AttributeOverride(name = "phone", column = @Column(name = "ship_phone", length = 30)),
        @AttributeOverride(name = "address1", column = @Column(name = "ship_address1", length = 150)),
        @AttributeOverride(name = "address2", column = @Column(name = "ship_address2", length = 150)),
        @AttributeOverride(name = "city", column = @Column(name = "ship_city", length = 80)),
        @AttributeOverride(name = "province", column = @Column(name = "ship_province", length = 2)),
        @AttributeOverride(name = "postalCode", column = @Column(name = "ship_postal_code", length = 7)),
        @AttributeOverride(name = "country", column = @Column(name = "ship_country", length = 40))
    })
    private Address shipping;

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

    public AccountProfile() {}

    public Long getId() { return id; }
    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }
    public Address getShipping() { return shipping; }
    public void setShipping(Address shipping) { this.shipping = shipping; }
    public Address getBilling() { return billing; }
    public void setBilling(Address billing) { this.billing = billing; }
}
