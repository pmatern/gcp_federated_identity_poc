package com.example.servicedemo.repository;

import com.example.servicedemo.model.Customer;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * In-memory implementation of CustomerRepositoryInterface using thread-safe data structures.
 *
 * <p>This repository provides data access methods for customer entities using
 * in-memory storage with ConcurrentHashMap for thread safety. It implements
 * all the query methods for customer management.</p>
 *
 * <p>Available operations:</p>
 * <ul>
 *   <li>Basic CRUD operations</li>
 *   <li>Find customers by email address</li>
 *   <li>Find customers by last name</li>
 *   <li>Find customers by first and last name combination</li>
 *   <li>Count all customers in the system</li>
 *   <li>Find customers by email pattern matching</li>
 * </ul>
 *
 * @author Service Demo Team
 * @version 1.0
 * @since 1.0
 */
@Repository
@Primary
public class InMemoryCustomerRepository implements CustomerRepositoryInterface {

    private final ConcurrentHashMap<String, Customer> customerStore = new ConcurrentHashMap<>();

    @Override
    public Customer save(Customer entity) {
        Objects.requireNonNull(entity, "Customer entity cannot be null");
        Objects.requireNonNull(entity.getCustomerId(), "Customer ID cannot be null");
        customerStore.put(entity.getCustomerId(), entity);
        return entity;
    }

    @Override
    public Optional<Customer> findById(String id) {
        Objects.requireNonNull(id, "Customer ID cannot be null");
        return Optional.ofNullable(customerStore.get(id));
    }

    @Override
    public boolean existsById(String id) {
        Objects.requireNonNull(id, "Customer ID cannot be null");
        return customerStore.containsKey(id);
    }

    @Override
    public Iterable<Customer> findAll() {
        return new ArrayList<>(customerStore.values());
    }

    @Override
    public long count() {
        return customerStore.size();
    }

    @Override
    public void deleteById(String id) {
        Objects.requireNonNull(id, "Customer ID cannot be null");
        customerStore.remove(id);
    }

    @Override
    public Optional<Customer> findByEmail(String email) {
        Objects.requireNonNull(email, "Email cannot be null");
        return customerStore.values().stream()
                .filter(customer -> email.equals(customer.getEmail()))
                .findFirst();
    }

    @Override
    public List<Customer> findByLastName(String lastName) {
        Objects.requireNonNull(lastName, "Last name cannot be null");
        return customerStore.values().stream()
                .filter(customer -> lastName.equals(customer.getLastName()))
                .collect(Collectors.toList());
    }

    @Override
    public List<Customer> findByFirstNameAndLastName(String firstName, String lastName) {
        Objects.requireNonNull(firstName, "First name cannot be null");
        Objects.requireNonNull(lastName, "Last name cannot be null");
        return customerStore.values().stream()
                .filter(customer -> firstName.equals(customer.getFirstName())
                        && lastName.equals(customer.getLastName()))
                .collect(Collectors.toList());
    }

    @Override
    public long countAllCustomers() {
        return customerStore.size();
    }

    @Override
    public List<Customer> findByEmailPattern(String emailPattern) {
        Objects.requireNonNull(emailPattern, "Email pattern cannot be null");
        // Convert SQL LIKE pattern to Java regex
        String regex = emailPattern.replace("%", ".*").replace("_", ".");
        return customerStore.values().stream()
                .filter(customer -> customer.getEmail() != null
                        && customer.getEmail().matches(regex))
                .collect(Collectors.toList());
    }

    @Override
    public Optional<Customer> findMostRecentCustomer() {
        return customerStore.values().stream()
                .filter(customer -> customer.getCreatedAt() != null)
                .max(Comparator.comparing(Customer::getCreatedAt));
    }

    @Override
    public List<Customer> findCustomersCreatedBetween(LocalDateTime startTime, LocalDateTime endTime) {
        Objects.requireNonNull(startTime, "Start time cannot be null");
        Objects.requireNonNull(endTime, "End time cannot be null");
        return customerStore.values().stream()
                .filter(customer -> customer.getCreatedAt() != null
                        && !customer.getCreatedAt().isBefore(startTime)
                        && !customer.getCreatedAt().isAfter(endTime))
                .sorted(Comparator.comparing(Customer::getCreatedAt))
                .collect(Collectors.toList());
    }

    @Override
    public boolean existsByEmail(String email) {
        Objects.requireNonNull(email, "Email cannot be null");
        return customerStore.values().stream()
                .anyMatch(customer -> email.equals(customer.getEmail()));
    }
}
