resource "aws_sns_topic" "manual_review_alerts" {
  name = var.topic_name

  tags = merge(var.tags, {
    Name = var.topic_name
  })
}

resource "aws_sns_topic_subscription" "email" {
  count     = var.alert_email != "" ? 1 : 0
  topic_arn = aws_sns_topic.manual_review_alerts.arn
  protocol  = "email"
  endpoint  = var.alert_email
}
