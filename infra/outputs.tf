output "swagger_url" {
  value = "http://${aws_instance.app.public_dns}/swagger-ui.html"
}

output "health_url" {
  value = "http://${aws_instance.app.public_dns}/actuator/health/readiness"
}

output "image" {
  description = "Build and push the app under this name."
  value       = "${aws_ecr_repository.app.repository_url}:latest"
}

output "registry" {
  value = split("/", aws_ecr_repository.app.repository_url)[0]
}

output "instance_id" {
  value = aws_instance.app.id
}
