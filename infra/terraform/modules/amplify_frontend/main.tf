resource "aws_amplify_app" "frontend" {
  name     = "${var.project_name}-frontend"
  platform = "WEB"

  custom_rule {
    source = "</^[^.]+$|\\.(?!(css|gif|ico|jpg|js|png|txt|svg|woff|woff2|ttf|map|json)$)([^.]+$)/>"
    status = "200"
    target = "/index.html"
  }

  tags = merge(var.tags, {
    Name = "${var.project_name}-frontend"
  })
}

resource "aws_amplify_branch" "main" {
  app_id      = aws_amplify_app.frontend.id
  branch_name = var.branch_name
  stage       = "PRODUCTION"

  tags = var.tags
}
