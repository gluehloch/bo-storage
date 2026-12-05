/*
 * ============================================================================
 * Project betoffice-storage
 * Copyright (c) 2000-2024 by Andre Winkler. All rights reserved.
 * ============================================================================
 *          GNU GENERAL PUBLIC LICENSE
 *  TERMS AND CONDITIONS FOR COPYING, DISTRIBUTION AND MODIFICATION
 *
 *   This program is free software; you can redistribute it and/or modify
 *   it under the terms of the GNU General Public License as published by
 *   the Free Software Foundation; either version 2 of the License, or
 *   (at your option) any later version.
 *
 *   This program is distributed in the hope that it will be useful,
 *   but WITHOUT ANY WARRANTY; without even the implied warranty of
 *   MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 *   GNU General Public License for more details.
 *
 *   You should have received a copy of the GNU General Public License
 *   along with this program; if not, write to the Free Software
 *   Foundation, Inc., 59 Temple Place, Suite 330, Boston, MA  02111-1307  USA
 *
 */

package de.betoffice.validation;

import java.util.Optional;
import java.util.function.Function;
import java.util.function.Supplier;

import de.betoffice.validation.ValidationMessage.MessageType;

/**
 * A service result.
 * 
 * @author Andre Winkler
 */
public interface ServiceResult<T> {

    <R> Optional<R> map(Function<T, R> mapper);

    Optional<T> result();

    <X extends Throwable> T orElseThrow(Supplier<? extends X> exceptionSupplier) throws X;

    T orElseThrow();

    ValidationMessages messages();

    boolean containsAnError();

    boolean isSuccessful();

    default boolean isFailure() {
        return !isSuccessful();
    }

    static <T> ServiceResult<T> of(final Optional<T> result) {
        return of(result, ValidationMessages.empty());
    }

    static <T> ServiceResult<T> of(final Optional<T> result, final ValidationMessages messages) {
        if (result.isPresent()) {
            return ServiceResult.success(result.get());
        } else {
            return ServiceResult.failure(messages);
        }
    }

    static ServiceResult<Void> success() {
        return DefaultServiceResult.success();
    }

    static <T> ServiceResult<T> success(final T result) {
        return DefaultServiceResult.success(result);
    }

    static <T> ServiceResult<T> failure() {
        return DefaultServiceResult.failure();
    }

    static <T> ServiceResult<T> failure(final ValidationMessage validationMessage) {
        return DefaultServiceResult.failure(validationMessage);
    }

    static <T> ServiceResult<T> failure(final ValidationMessages validationMessages) {
        return DefaultServiceResult.failure(validationMessages);
    }

    static <T> ServiceResult<T> failure(MessageType errorType) {
        return DefaultServiceResult.failure(errorType);
    }

    static <T> ServiceResult<T> failureWithFormattedError(final MessageType errorType, final Object messageParam) {
        return DefaultServiceResult.failureWithFormattedError(errorType, new Object[] { messageParam });
    }

}
