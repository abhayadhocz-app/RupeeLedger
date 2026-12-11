package com.example.sms

data class SmsSampleTemplate(
    val id: String,
    val label: String,
    val subtitle: String,
    val sender: String,
    val body: String
)

object SmsSamples {
    val samples: List<SmsSampleTemplate> = listOf(
        SmsSampleTemplate(
            id = "upi_debit",
            label = "UPI Debit",
            subtitle = "HDFC UPI • ₹185.00 to Swiggy",
            sender = "AX-HDFCBK",
            body = "Rs.185.00 debited from A/c XX1234 on 10-Dec-26 to VPA swiggy@icici (UPI Ref No 434512890123). Avl Bal Rs.48,215.00."
        ),
        SmsSampleTemplate(
            id = "salary_credit",
            label = "Salary Credit",
            subtitle = "SBI Bank • ₹85,000.00 Salary",
            sender = "JD-SBIUPI",
            body = "Dear Customer, your A/c XX1234 is credited with INR 85,000.00 on 01-Dec-26 info NEFT/Salary Dec 2026 by ACME TECH PVT LTD. Avl Bal INR 1,33,215.00."
        ),
        SmsSampleTemplate(
            id = "cc_spend",
            label = "Credit Card Spend",
            subtitle = "ICICI CC • ₹4,299.00 at Amazon",
            sender = "VM-ICICIB",
            body = "INR 4,299.00 spent on ICICI Bank Credit Card XX5678 at AMAZON INDIA on 10-Dec-26. Avl Limit: INR 1,45,701.00."
        ),
        SmsSampleTemplate(
            id = "atm_withdrawal",
            label = "ATM Withdrawal",
            subtitle = "HDFC Bank -> Cash • ₹5,000.00",
            sender = "AD-HDFCBK",
            body = "Rs. 5,000.00 withdrawn at ATM from A/c XX1234 on 10-Dec-26 at MG ROAD ATM. Cash withdrawal ref 998123. Avl Bal Rs.43,215.00."
        )
    )
}
