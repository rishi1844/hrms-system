package com.hrms_backend.Service;

import com.hrms_backend.DTO.EmployeeProfileDto.Contact;
import com.hrms_backend.DTO.EmployeeProfileDto.ContactUpdate;
import com.hrms_backend.Entity.EmergencyContact;
import com.hrms_backend.Entity.Employee;
import com.hrms_backend.Exception.ResourceConflictException;
import com.hrms_backend.Exception.ResourceNotFoundException;
import com.hrms_backend.Repository.EmergencyContactRepo;
import com.hrms_backend.Repository.EmployeeRepo;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional(readOnly = true)
public class EmergencyContactService {

    private final EmployeeRepo employeeRepo;
    private final EmergencyContactRepo contactRepo;

    public EmergencyContactService(EmployeeRepo employeeRepo, EmergencyContactRepo contactRepo) {
        this.employeeRepo = employeeRepo;
        this.contactRepo = contactRepo;
    }

    public List<Contact> list(Long employeeId) {
        if (!employeeRepo.existsById(employeeId)) {
            throw new ResourceNotFoundException("Employee profile not found");
        }
        return contactRepo.findByEmployee_IdOrderByIdAsc(employeeId).stream().map(this::toResponse).toList();
    }

    @Transactional
    public Contact add(Long employeeId, ContactUpdate request) {
        Employee employee = lockEmployee(employeeId);
        List<EmergencyContact> contacts = contactRepo.findByEmployee_IdOrderByIdAsc(employeeId);
        if (contacts.size() >= 10) {
            throw new ResourceConflictException("An employee can have up to 10 emergency contacts");
        }
        EmergencyContact contact = new EmergencyContact();
        contact.setEmployee(employee);
        contact.setPrimaryContact(contacts.isEmpty());
        apply(contact, request);
        return toResponse(contactRepo.save(contact));
    }

    @Transactional
    public Contact update(Long employeeId, Long contactId, ContactUpdate request) {
        lockEmployee(employeeId);
        EmergencyContact contact = find(employeeId, contactId);
        apply(contact, request);
        return toResponse(contact);
    }

    @Transactional
    public Contact makePrimary(Long employeeId, Long contactId) {
        lockEmployee(employeeId);
        EmergencyContact target = find(employeeId, contactId);
        for (EmergencyContact contact : contactRepo.findByEmployee_IdOrderByIdAsc(employeeId)) {
            contact.setPrimaryContact(contact.getId().equals(contactId));
        }
        return toResponse(target);
    }

    @Transactional
    public void delete(Long employeeId, Long contactId) {
        lockEmployee(employeeId);
        EmergencyContact contact = find(employeeId, contactId);
        contactRepo.delete(contact);
        if (contact.isPrimaryContact()) {
            contactRepo.findByEmployee_IdOrderByIdAsc(employeeId).stream().findFirst()
                    .ifPresent(next -> next.setPrimaryContact(true));
        }
    }

    private Employee lockEmployee(Long employeeId) {
        return employeeRepo.findByIdForUpdate(employeeId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee profile not found"));
    }

    private EmergencyContact find(Long employeeId, Long contactId) {
        return contactRepo.findByIdAndEmployee_Id(contactId, employeeId)
                .orElseThrow(() -> new ResourceNotFoundException("Emergency contact not found"));
    }

    private void apply(EmergencyContact contact, ContactUpdate request) {
        contact.setName(request.name().strip());
        contact.setRelationship(request.relationship().strip());
        contact.setPhoneNumber(request.phoneNumber());
    }

    private Contact toResponse(EmergencyContact contact) {
        return new Contact(contact.getId(), contact.getName(), contact.getRelationship(), contact.getPhoneNumber(),
                contact.isPrimaryContact());
    }
}
