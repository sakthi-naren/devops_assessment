# High-Availability Redis Cluster: Automated Provisioning & Zero-Downtime Upgrade Pipeline

An enterprise-grade DevOps automation framework that provisions a highly available 6-node Redis Cluster (3 Masters, 3 Replicas) over simulated containerized infrastructure using Podman/Docker and Ansible, orchestrated seamlessly via a compiled Java CLI Tool. 

This framework demonstrates a robust, production-ready pipeline for executing a **Zero-Downtime Rolling Upgrade** of the cluster database engines from version 7.0.15 to 7.2.6 while maintaining complete data integrity and service availability.

---

## 📐 Architecture Overview

The system architecture utilizes 6 containerized instances running on an isolated virtual bridge network (10.10.0.0/24). The workload and data storage are evenly divided across 16,384 cryptographic hash slots.

* Masters (Workload & Sharding): redis-node-1, redis-node-2, redis-node-3
* Replicas (High-Availability Backups): redis-node-4, redis-node-5, redis-node-6

### Replication Pairs & Slot Topology

| Node Name | Node Role | Internal Cluster IP | Assigned Hash Slots | Shadow Replica Backup |
| :--- | :--- | :--- | :--- | :--- |
| redis-node-1 | Master 1 | 10.10.0.11:6379 | 0 to 5460 | redis-node-5 (10.10.0.15) |
| redis-node-2 | Master 2 | 10.10.0.12:6379 | 5461 to 10922 | redis-node-6 (10.10.0.16) |
| redis-node-3 | Master 3 | 10.10.0.13:6379 | 10923 to 16383 | redis-node-4 (10.10.0.14) |

---

## 🛠️ Prerequisites & Local Environment Setup

Ensure the following runtimes are installed on your local host system before running the orchestration engine:
* Container Engine: Podman (recommended) or Docker Desktop
* Automation Framework: Ansible (ansible-playbook v2.14+)
* Development Kit: Java Development Kit (JDK 11 or higher)

### 1. Initialize the Container Infrastructure
Navigate to the infrastructure subdirectory and spin up the clean, baseline virtual servers:
cd infra
podman-compose up -d --build
cd ..

### 2. Establish Passwordless SSH Handshake
Distribute your local automation public key across all container endpoints to clear password prompts for Ansible. Enter the root password (root) when prompted for each port:
for port in {2201..2206}; do ssh-copy-id -i ~/.ssh/redis_cluster_key.pub -p $port root@127.0.0.1; done

### 3. Compile the Java Orchestration CLI
Compile the primary automation router binary from the root directory:
javac RedisTool.java
chmod +x redis-tool

---

## 🚀 Operational Lifecycle Controls

The compiled redis-tool execution binary handles all complex infrastructure lifecycle stages through simple terminal arguments.

### Phase 1: Cluster Provisioning
Compiles Redis version 7.0.15 from source code across all target servers sequentially, deploys tailored configurations, links the network matrix, and establishes the cluster layout:
./redis-tool provision

### Phase 2: Telemetry Check
Fetches live health diagnostic schemas and physical cluster topologies from the engine mesh layout to confirm high-availability readiness:
./redis-tool status

### Phase 3: Deterministic Data Seeding
Populates the cluster with 1,000 key-value items. Keys are mathematically mapped into appropriate shards using deterministic SHA-256 signatures:
./redis-tool data seed

### Phase 4: Zero-Downtime Rolling Upgrade
Executes the strategic software migration from version 7.0.15 to 7.2.6. 
* Step 1: Upgrades passive replica nodes first (zero impact on client traffic).
* Step 2: Issues a cryptographic CLUSTER FAILOVER to safely promote upgraded replicas to active masters.
* Step 3: Updates the demoted master nodes seamlessly with zero cluster downtime.
./redis-tool upgrade

### Phase 5: Integrity Verification
Reads back all 1,000 original keys, recomputes their SHA-256 signatures locally in Java, and verifies that zero data bytes were dropped during the engine migration:
./redis-tool data verify

---

## 📂 Project Structure & Artifact Registry

submission/
├── RedisTool.java           # Primary Java Orchestration Tool logic
├── RedisTool.class          # Compiled Java bytecode
├── redis-tool               # Bash script wrapper shortcut
├── infra/
│   └── compose.yml          # Podman/Docker infrastructure mapping
├── ansible/
│   ├── inventory/
│   │   └── hosts.ini        # Target node IP and SSH port registries
│   ├── templates/
│   │   └── redis.conf.j2    # Customized Redis clustering configurations template
│   └── playbooks/
│       ├── install_tasks.yml # Decoupled, reusable source compilation core
│       ├── provision.yml     # Baseline deployment script
│       ├── cluster_init.yml  # Network mesh creation logic
│       ├── status.yml        # Telemetry dashboard extractor
│       ├── upgrade_single.yml# Replica targeted engine upgrades loop
│       └── upgrade_master.yml# Failover promotion and master rollover core
└── output/                  # Mandatory Evaluator Verification Logs
    ├── provision_output.txt # Verification of complete Ansible configuration setup
    ├── status_output.txt    # Verification of active 3-Master/3-Replica mapping
    ├── data_seed_output.txt # Verification of initial 1,000 keys generation
    ├── upgrade_output.txt   # Verification of step-by-step rolling migrations
    └── verify_output.txt    # Post-upgrade validation showing 100% data preservation

---

## 🧠 Core Engineering Principles Demonstrated

* Decoupled Task Architecture: Core installation routines are separated into standalone task files (install_tasks.yml) to allow the structural reuse of build logic during both fresh setups (7.0.15) and upgrades (7.2.6).
* Dynamic Variable Scope Escalation: Leverages Ansible hostvars dictionary evaluation patterns to successfully preserve individual container configuration properties (redis_cluster_ip) when executing tasks via loop delegation (delegate_to: localhost).
* Hard Infrastructure Recovery Routine: If an unclean state is detected ([ERR] Node is not empty), the environment can be fully recovered by forcing a complete container teardown and a local volume cache reset:
cd infra && podman-compose down && podman volume prune -f
