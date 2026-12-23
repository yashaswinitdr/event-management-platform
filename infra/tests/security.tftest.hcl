# Runs with a fake AWS provider: no account, no cost, nothing is created.
mock_provider "aws" {
  mock_data "aws_availability_zones" {
    defaults = { names = ["us-east-1a", "us-east-1b"] }
  }
  mock_resource "aws_ecr_repository" {
    defaults = {
      arn            = "arn:aws:ecr:us-east-1:123456789012:repository/demo"
      repository_url = "123456789012.dkr.ecr.us-east-1.amazonaws.com/demo"
    }
  }
  mock_resource "aws_db_instance" {
    defaults = {
      endpoint           = "demo.example.us-east-1.rds.amazonaws.com:5432"
      master_user_secret = [{ secret_arn = "arn:aws:secretsmanager:us-east-1:123456789012:secret:demo", secret_status = "active", kms_key_id = "demo" }]
    }
  }
}

variables {
  allowed_cidr = "203.0.113.7/32"
  budget_email = "test@example.com"
}

run "only_the_visitor_reaches_the_app" {
  assert {
    condition     = aws_vpc_security_group_ingress_rule.app_http.cidr_ipv4 == "203.0.113.7/32" && aws_vpc_security_group_ingress_rule.app_http.to_port == 80
    error_message = "The app must be open on port 80 for allowed_cidr only."
  }
}

run "database_is_private_and_encrypted" {
  assert {
    condition     = !aws_db_instance.main.publicly_accessible && aws_db_instance.main.storage_encrypted
    error_message = "The database must be private and encrypted."
  }
  assert {
    condition     = aws_vpc_security_group_ingress_rule.database.referenced_security_group_id == aws_security_group.app.id
    error_message = "Only the app server may connect to the database."
  }
  assert {
    condition     = aws_db_instance.main.manage_master_user_password && aws_db_instance.main.password == null
    error_message = "The database password must not be in Terraform."
  }
}

run "destroy_leaves_nothing_behind" {
  assert {
    condition     = aws_db_instance.main.skip_final_snapshot && !aws_db_instance.main.deletion_protection && aws_ecr_repository.app.force_delete
    error_message = "terraform destroy must be able to delete everything."
  }
}

run "whole_internet_is_refused" {
  command = plan
  variables {
    allowed_cidr = "0.0.0.0/0"
  }
  expect_failures = [var.allowed_cidr]
}
