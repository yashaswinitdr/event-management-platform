# One-day AWS demo

Terraform creates everything, you show the demo, and Terraform deletes everything the same day.

```
You (one IP address) --HTTP--> EC2 server (public subnet, Docker) --TLS--> RDS PostgreSQL (private subnets)
                                  |-- downloads the app image from ECR
                                  |-- reads the database password from Secrets Manager
```

**Cost:** about 1.15 USD per day (estimate for us-east-1, December 2026: server 0.50, database 0.46, public IP 0.12, disk and secret 0.07). It keeps costing money until you run `terraform destroy`.

## Before you start
- An AWS account, and the AWS CLI signed in to it. Do not use the root user. `aws sts get-caller-identity` shows who you are.
- Terraform 1.9 or newer, and Docker.

## Start
Run these in PowerShell from this `infra` folder.

1. Copy `terraform.tfvars.example` to `terraform.tfvars` and fill in your IP address and email.
2. Create everything. Read the plan before you type `yes`. The database takes about 10 minutes.
   ```powershell
   terraform init
   terraform apply
   ```
3. Build the app and upload it:
   ```powershell
   $image = terraform output -raw image
   $registry = terraform output -raw registry
   cmd /c "aws ecr get-login-password --region us-east-1 | docker login --username AWS --password-stdin $registry"
   docker build -t $image ..
   docker push $image
   ```
4. The server looks for the image every 20 seconds and starts it by itself. After a minute or two, open the address from:
   ```powershell
   terraform output -raw swagger_url
   ```

## Delete (the same day)
```powershell
terraform destroy
terraform state list
```
The second command must print nothing. Check the AWS Billing page the next day too, because cost data arrives hours late. Keep the `terraform.tfstate` file until then: without it, Terraform no longer knows what to delete.

## If something does not work
- **The page does not load:** your IP address may have changed. Update `allowed_cidr` and run `terraform apply` again.
- **The app does not start:** open a terminal on the server and read its log:
  ```powershell
  aws ssm start-session --region us-east-1 --target (terraform output -raw instance_id)
  ```
  ```bash
  sudo journalctl -u event-ticketing -n 50
  ```
  This needs the Session Manager plugin for the AWS CLI. You can also use "Connect" on the EC2 page in the AWS console.

## What is different from production
This setup is cheap and easy to delete. For real users I would add HTTPS with a domain and load balancer, at least two app servers, a standby database with backups and deletion protection, fixed image versions instead of `latest`, central logs, and remote Terraform state.
