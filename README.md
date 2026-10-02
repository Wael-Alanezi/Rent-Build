# Rent & Build

[![CI](https://github.com/Wael-Alanezi/Rent-Build/actions/workflows/ci.yml/badge.svg)](https://github.com/Wael-Alanezi/Rent-Build/actions/workflows/ci.yml)

An online marketplace for renting construction vehicles in Saudi Arabia. Owners list equipment, and renters search, compare, book, pay and message.

Built with Java 21, Spring Boot 4, MySQL 8.4, React 19 and Vite.

## Run locally

```bash
docker compose up -d mysql
cd backend && ./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
cd frontend && npm install && npm run dev
```

The app runs at http://localhost:5173, and the API docs are at http://localhost:8080/api/swagger-ui.html.
