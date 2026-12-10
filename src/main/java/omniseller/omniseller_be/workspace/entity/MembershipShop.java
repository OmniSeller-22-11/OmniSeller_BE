package omniseller.omniseller_be.workspace.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

@Entity
@Table(name = "membership_shop")
@IdClass(MembershipShopId.class)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class MembershipShop {

    @Id
    @Column(name = "membership_id", nullable = false)
    private UUID membershipId;

    @Id
    @Column(name = "shop_id", nullable = false)
    private UUID shopId;
}
