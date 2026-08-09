package com.prizm.campaign;

import com.prizm.campaign.dto.RedeemResponse;
import com.prizm.campaign.model.Campaign;
import com.prizm.campaign.model.Voucher;
import com.prizm.campaign.repository.CampaignRepository;
import com.prizm.campaign.repository.RedemptionRepository;
import com.prizm.campaign.repository.VoucherRepository;
import com.prizm.campaign.service.AuditClient;
import com.prizm.campaign.service.VoucherService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.annotation.DirtiesContext;

import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest
@DirtiesContext(classMode = DirtiesContext.ClassMode.BEFORE_EACH_TEST_METHOD)
class VoucherServiceTest {

    @Autowired
    private VoucherService voucherService;

    @Autowired
    private VoucherRepository voucherRepository;

    @Autowired
    private CampaignRepository campaignRepository;

    @Autowired
    private RedemptionRepository redemptionRepository;

    @MockBean
    private AuditClient auditClient;

    @Test
    void newUserFirstRedemptionSucceeds() {
        RedeemResponse res = voucherService.redeem("RAYA-0001", "new-user");
        assertEquals("OK", res.getResult());
    }

    @Test
    void sameUserSecondRedemptionInCampaignSucceeds() {
        voucherService.redeem("RAYA-0001", "repeat-user");

        RedeemResponse res = voucherService.redeem("RAYA-0002", "repeat-user");

        assertEquals("OK", res.getResult());
    }

    @Test
    void sameUserThirdRedemptionInCampaignFailsAtLimit() {
        voucherService.redeem("RAYA-0001", "limit-user");
        voucherService.redeem("RAYA-0002", "limit-user");

        RedeemResponse res = voucherService.redeem("RAYA-0003", "limit-user");

        assertEquals("FAILED", res.getResult());
        assertEquals("User redemption limit reached", res.getMessage());
    }

    @Test
    void seededUserAtLimitCannotRedeemAnotherVoucherInCampaign() {
        RedeemResponse res = voucherService.redeem("RAYA-0001", "user-99");

        assertEquals("FAILED", res.getResult());
        assertEquals("User redemption limit reached", res.getMessage());
    }

    @Test
    void sameUserCanRedeemInAnotherCampaign() {
        RedeemResponse res = voucherService.redeem("MRDK-0001", "user-99");

        assertEquals("OK", res.getResult());
    }

    @Test
    void limitFailureDoesNotChangeVoucherStockOrRedemptionCount() {
        Voucher voucherBefore = voucherRepository.findByCode("RAYA-0001");
        Campaign campaignBefore = campaignRepository.findById(1L).orElseThrow();
        long redemptionCountBefore = redemptionRepository.count();
        String voucherStatusBefore = voucherBefore.getStatus();
        int remainingStockBefore = campaignBefore.getRemainingStock();

        RedeemResponse res = voucherService.redeem("RAYA-0001", "user-99");

        Voucher voucherAfter = voucherRepository.findByCode("RAYA-0001");
        Campaign campaignAfter = campaignRepository.findById(1L).orElseThrow();
        assertEquals("FAILED", res.getResult());
        assertEquals(voucherStatusBefore, voucherAfter.getStatus());
        assertEquals(remainingStockBefore, campaignAfter.getRemainingStock());
        assertEquals(redemptionCountBefore, redemptionRepository.count());
    }

    @Test
    void redeemAlreadyRedeemedVoucherFails() {
        RedeemResponse res = voucherService.redeem("RAYA-0004", "user-2");
        assertEquals("FAILED", res.getResult());
    }

    @Test
    void redeemUnknownCodeFails() {
        RedeemResponse res = voucherService.redeem("NOPE-9999", "user-3");
        assertEquals("FAILED", res.getResult());
    }
}
