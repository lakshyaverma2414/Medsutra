package com.medsutra.transfer;
import org.springframework.data.jpa.repository.JpaRepository; import java.util.*;
public interface BloodNetworkTransferRepository extends JpaRepository<BloodNetworkTransfer, Integer> {List<BloodNetworkTransfer> findAllByOrderByCreatedAtDesc();
}
