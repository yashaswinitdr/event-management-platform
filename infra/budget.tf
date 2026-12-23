# Sends an email only. A budget does not stop anything, terraform destroy does.
# AWS updates cost data a few times a day, so the email can arrive hours late.
resource "aws_budgets_budget" "demo" {
  name         = var.name
  budget_type  = "COST"
  limit_amount = "5"
  limit_unit   = "USD"
  time_unit    = "MONTHLY"

  dynamic "notification" {
    for_each = [40, 100] # percent: 2 USD and 5 USD
    content {
      comparison_operator        = "GREATER_THAN"
      notification_type          = "ACTUAL"
      threshold                  = notification.value
      threshold_type             = "PERCENTAGE"
      subscriber_email_addresses = [var.budget_email]
    }
  }
}
