package rs.teslaris.project.repository.funding;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import rs.teslaris.project.model.funding.FundingCall;

@Repository
public interface FundingCallRepository extends JpaRepository<FundingCall, Integer> {

    @Query("SELECT COUNT(f) > 0 FROM Funding f " +
        "WHERE f.fundingCall.id = :fundingCallId")
    boolean hasFunding(Integer fundingCallId);

    @Query("SELECT COUNT(fp) > 0 FROM FundingApplication fp " +
        "WHERE fp.fundingCall.id = :fundingCallId")
    boolean hasFundingApplications(Integer fundingCallId);

    @Query("SELECT COUNT(fc) > 0 FROM FundingCall fc WHERE fc.amount.currency.id = :currencyId")
    boolean isCurrencyInUse(Integer currencyId);

    List<FundingCall> findByFunderId(Integer funderId);
}
