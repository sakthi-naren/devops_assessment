# High-Availability Redis Cluster: Automated Provisioning & Zero-Downtime Upgrade Pipeline

An enterprise-grade DevOps automation framework that provisions a highly available 6-node Redis Cluster (3 Masters, 3 Replicas) over simulated containerized infrastructure using Podman/Docker and Ansible, orchestrated seamlessly via a compiled Java CLI Tool. 

This framework demonstrates a robust, production-ready pipeline for executing a **Zero-Downtime Rolling Upgrade** of the cluster database engines from version `7.0.15` to `7.2.6` while maintaining complete data integrity and service availability.

---

## 📐 Architecture Overview

The system architecture utilizes 6 containerized instances running on an isolated virtual bridge network (`10.10.0.0/24`). The workload and data storage are evenly divided across 16,384 cryptographic hash slots.

* **Masters (Workload & Sharding):** `redis-node-1`, `redis-node-2`, `redis-node-3`
* **Replicas (High-Availability Backups):** `redis-node-4`, `redis-node-5`, `redis-node-6`

### Replication Pairs & Slot Topology

| Node Name | Node Role | Internal Cluster IP | Assigned Hash Slots | Shadow Replica Backup |
| :--- | :--- | :--- | :--- | :--- |
| `redis-node-1` | **Master 1** | `10.10.0.11:6379` | `0` to `5460` | `redis-node-5` (`10.10.0.15`) |
| `redis-node-2` | **Master 2** | `10.10.0.12:6379` | `5461` to `10922` | `redis-node-6` (`10.10.0.16`) |
| `redis-node-3` | **Master 3** | `10.10.0.13:6379` | `10923` to `16383` | `redis-node-4` (`10.10.0.14`) |

---

## 🛠️ Prerequisites & Local Environment Setup

Ensure the following runtimes are installed on your local host system before running the orchestration engine:
* **Container Engine:** Podman (recommended) or Docker Desktop
* **Automation Framework:** Ansible (`ansible-playbook` v2.14+)
* **Development Kit:** Java Development Kit (JDK 11 or higher)

### 1. Initialize the Container Infrastructure
Navigate to the infrastructure subdirectory and spin up the clean, baseline virtual servers:
```bash
cd infra
podman-compose up -d --build
cd ..
