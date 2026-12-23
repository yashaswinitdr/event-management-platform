variable "allowed_cidr" {
  description = "Who can open the demo. Use your own IP address followed by /32, because the demo has no HTTPS."
  type        = string

  validation {
    condition     = can(cidrhost(var.allowed_cidr, 0)) && !endswith(var.allowed_cidr, "/0")
    error_message = "Use an address like 203.0.113.7/32. Opening the demo to the whole internet is not allowed."
  }
}

variable "budget_email" {
  description = "Where AWS sends the cost warning."
  type        = string
}

variable "region" {
  type    = string
  default = "us-east-1"
}

variable "name" {
  type    = string
  default = "event-ticketing-demo"
}

variable "instance_type" {
  description = "2 GB of memory, so Java starts comfortably. Must be x86, because the image is built on an x86 laptop."
  type        = string
  default     = "t3.small"
}
